import { Client, type IMessage } from "@stomp/stompjs";
import SockJS from "sockjs-client";
import { createContext, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { apiClient } from "../api/client";
import { tokenStorage } from "../api/tokenStorage";
import { useAuth } from "../auth/AuthContext";

export interface RealtimeNotification {
  id: string;
  type: string;
  title: string;
  message: string;
  occurredAt: string;
}

interface NotificationsContextValue {
  notifications: RealtimeNotification[];
  unreadCount: number;
  isConnected: boolean;
  markAllRead: () => void;
}

const NotificationsContext = createContext<NotificationsContextValue | undefined>(undefined);

const MAX_NOTIFICATIONS = 50;

/**
 * Phase 8: a live STOMP-over-SockJS connection to the backend's /ws endpoint, subscribed to
 * /topic/admin-notifications (new invoice, payment received, low stock - see
 * backend's RealtimeNotificationListener). The JWT access token is passed as a query param
 * because SockJS's handshake has no equivalent to a normal REST Bearer header; the backend's
 * JwtHandshakeInterceptor validates it there instead of the usual filter chain.
 */
export function NotificationsProvider({ children }: { children: ReactNode }) {
  const { isAuthenticated } = useAuth();
  const [notifications, setNotifications] = useState<RealtimeNotification[]>([]);
  const [unreadCount, setUnreadCount] = useState(0);
  const [isConnected, setIsConnected] = useState(false);
  const clientRef = useRef<Client | null>(null);

  useEffect(() => {
    if (!isAuthenticated) {
      clientRef.current?.deactivate();
      clientRef.current = null;
      setIsConnected(false);
      return;
    }

    const token = tokenStorage.getAccessToken();
    if (!token) {
      return;
    }

    const baseUrl = apiClient.defaults.baseURL ?? "http://localhost:8080";
    const client = new Client({
      webSocketFactory: () => new SockJS(`${baseUrl}/ws?token=${encodeURIComponent(token)}`),
      reconnectDelay: 5000,
      onConnect: () => {
        setIsConnected(true);
        client.subscribe("/topic/admin-notifications", (message: IMessage) => {
          const payload = JSON.parse(message.body) as Omit<RealtimeNotification, "id">;
          setNotifications((prev) =>
            [{ ...payload, id: crypto.randomUUID() }, ...prev].slice(0, MAX_NOTIFICATIONS),
          );
          setUnreadCount((prev) => prev + 1);
        });
      },
      onDisconnect: () => setIsConnected(false),
      onStompError: () => setIsConnected(false),
    });

    client.activate();
    clientRef.current = client;

    return () => {
      client.deactivate();
      clientRef.current = null;
    };
  }, [isAuthenticated]);

  const value = useMemo<NotificationsContextValue>(
    () => ({
      notifications,
      unreadCount,
      isConnected,
      markAllRead: () => setUnreadCount(0),
    }),
    [notifications, unreadCount, isConnected],
  );

  return <NotificationsContext.Provider value={value}>{children}</NotificationsContext.Provider>;
}

export function useNotifications(): NotificationsContextValue {
  const context = useContext(NotificationsContext);
  if (!context) {
    throw new Error("useNotifications must be used within a NotificationsProvider");
  }
  return context;
}
