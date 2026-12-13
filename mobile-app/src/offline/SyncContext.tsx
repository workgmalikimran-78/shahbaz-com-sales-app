import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { AppState } from "react-native";
import { useQueryClient } from "@tanstack/react-query";
import { useAuth } from "../auth/AuthContext";
import { deletePayment } from "../api/payments";
import { deleteSale } from "../api/sales";
import { isOnline as checkIsOnline } from "./network";
import {
  createPendingSale,
  discardPendingSale,
  listPendingSales,
  markSalePosting,
  retryPendingSale,
  updatePendingSale,
} from "./pendingSalesStore";
import {
  createPendingPayment,
  discardPendingPayment,
  listPendingPayments,
  markPaymentPosting,
  retryPendingPayment,
  updatePendingPayment,
} from "./pendingPaymentsStore";
import { syncPendingPayments, syncPendingSales } from "./syncEngine";
import type {
  PendingPayment,
  PendingPaymentAllocation,
  PendingPaymentMethod,
  PendingSale,
  PendingSaleItem,
} from "./types";

const POLL_INTERVAL_MS = 15_000;

interface SyncContextValue {
  pendingSales: PendingSale[];
  pendingPayments: PendingPayment[];
  isSyncing: boolean;
  isOnline: boolean;
  pendingCount: number;
  /** Creates a new draft invoice (existingId omitted) or saves edits to one still-DRAFT (existingId given) - never posts it. */
  saveDraftSale: (
    customerId: string,
    customerName: string,
    items: PendingSaleItem[],
    estimatedGrandTotal: number,
    extras?: {
      vehicleNo?: string | null;
      referenceNo?: string | null;
      cartageAmount?: number | null;
      comments?: string | null;
      invoiceDate?: string | null;
      existingId?: string;
    },
  ) => Promise<void>;
  /** Marks a saved draft invoice to be posted - generates the invoice and updates stock/ledger once synced. */
  postDraftSale: (id: string) => Promise<void>;
  /** Discards a draft invoice permanently (best-effort deletes it server-side first if it had already synced). */
  discardDraftSale: (id: string) => Promise<void>;
  /** Creates a new draft slip (existingId omitted) or saves edits to one still-DRAFT (existingId given) - never posts it. */
  saveDraftPayment: (
    customerId: string,
    customerName: string,
    amount: number,
    paymentMethod: PendingPaymentMethod,
    allocations: PendingPaymentAllocation[],
    extras?: {
      notes?: string | null;
      discountAmount?: number | null;
      relatedPaymentId?: string | null;
      paymentDate?: string | null;
      existingId?: string;
    },
  ) => Promise<void>;
  /** Marks a saved draft to be posted - settles the invoice/ledger once synced. */
  postDraftPayment: (id: string) => Promise<void>;
  /** Discards a draft permanently (best-effort deletes it server-side first if it had already synced). */
  discardDraftPayment: (id: string) => Promise<void>;
  syncNow: () => Promise<void>;
  retrySale: (id: string) => Promise<void>;
  retryPayment: (id: string) => Promise<void>;
}

const SyncContext = createContext<SyncContextValue | undefined>(undefined);

/**
 * Owns the offline sales queue end to end: refreshes the in-memory list from SQLite, drives the
 * sync engine on a poll interval and whenever the app returns to the foreground, and exposes the
 * actions screens need (enqueue a new offline sale, force a sync, retry a failed one). Mirrors
 * AuthContext/CartContext's shape deliberately so the rest of the app composes the same way.
 */
export function SyncProvider({ children }: { children: ReactNode }) {
  const { isAuthenticated } = useAuth();
  const queryClient = useQueryClient();
  const [pendingSales, setPendingSales] = useState<PendingSale[]>([]);
  const [pendingPayments, setPendingPayments] = useState<PendingPayment[]>([]);
  const [isSyncing, setIsSyncing] = useState(false);
  const [isOnline, setIsOnline] = useState(true);
  const syncInFlight = useRef(false);

  // expo-sqlite's async API has no web implementation (see docs/OFFLINE_SYNC_DESIGN.md §7),
  // so the `expo start --web` dev preview would otherwise throw on every poll/foreground tick.
  // Treating that as "no queue available here" (rather than letting it propagate) keeps the
  // rest of the app usable in that preview - the same defensive shape as AuthContext's initial
  // token-storage check.
  const refresh = useCallback(async () => {
    try {
      setPendingSales(await listPendingSales());
    } catch {
      setPendingSales([]);
    }
    try {
      setPendingPayments(await listPendingPayments());
    } catch {
      setPendingPayments([]);
    }
  }, []);

  // A sale/payment queued while logged out (or whose session expired mid-queue) must never be
  // synced under someone else's token, and a 401 from a logged-out device isn't the server
  // rejecting the sale/payment itself - it would otherwise be mistaken for a terminal failure
  // (see syncEngine.ts). Gating the network half on auth state, while still loading/enqueuing
  // locally regardless, keeps both queues available offline even before login.
  const syncNow = useCallback(async () => {
    if (syncInFlight.current || !isAuthenticated) {
      return;
    }
    syncInFlight.current = true;
    setIsSyncing(true);
    try {
      await syncPendingSales();
      await syncPendingPayments();
      // A newly-synced sale/payment should show up in History/Dashboard/Payments without the
      // user having to manually pull-to-refresh - cheap to invalidate unconditionally (a
      // no-op when nothing changed or nothing's observing these keys right now).
      queryClient.invalidateQueries({ queryKey: ["sales"] });
      queryClient.invalidateQueries({ queryKey: ["invoices"] });
      queryClient.invalidateQueries({ queryKey: ["payments"] });
    } catch {
      // Same rationale as `refresh` above - a storage/platform-level failure (e.g. the web
      // preview) is not a reason to crash the poll loop; the next tick simply tries again.
    } finally {
      await refresh();
      setIsSyncing(false);
      syncInFlight.current = false;
    }
  }, [refresh, isAuthenticated, queryClient]);

  useEffect(() => {
    let cancelled = false;
    const pollConnectivity = () => {
      void checkIsOnline().then((online) => {
        if (!cancelled) {
          setIsOnline(online);
        }
      });
    };

    void refresh();
    void syncNow();
    pollConnectivity();

    const interval = setInterval(() => {
      void syncNow();
      pollConnectivity();
    }, POLL_INTERVAL_MS);
    const subscription = AppState.addEventListener("change", (state) => {
      if (state === "active") {
        void syncNow();
        pollConnectivity();
      }
    });

    return () => {
      cancelled = true;
      clearInterval(interval);
      subscription.remove();
    };
  }, [refresh, syncNow]);

  const saveDraftSale = useCallback(
    async (
      customerId: string,
      customerName: string,
      items: PendingSaleItem[],
      estimatedGrandTotal: number,
      extras?: {
        vehicleNo?: string | null;
        referenceNo?: string | null;
        cartageAmount?: number | null;
        comments?: string | null;
        invoiceDate?: string | null;
        existingId?: string;
      },
    ) => {
      if (extras?.existingId) {
        await updatePendingSale(
          extras.existingId,
          customerId,
          customerName,
          items,
          estimatedGrandTotal,
          extras?.vehicleNo ?? null,
          extras?.referenceNo ?? null,
          extras?.cartageAmount ?? null,
          extras?.comments ?? null,
        );
      } else {
        await createPendingSale(
          customerId,
          customerName,
          items,
          estimatedGrandTotal,
          extras?.vehicleNo ?? null,
          extras?.referenceNo ?? null,
          extras?.cartageAmount ?? null,
          extras?.comments ?? null,
          extras?.invoiceDate ?? null,
        );
      }
      await refresh();
      void syncNow();
    },
    [refresh, syncNow],
  );

  const postDraftSale = useCallback(
    async (id: string) => {
      await markSalePosting(id);
      await refresh();
      void syncNow();
    },
    [refresh, syncNow],
  );

  const discardDraftSale = useCallback(
    async (id: string) => {
      const existing = pendingSales.find((sale) => sale.id === id);
      if (existing?.serverSaleId && (await checkIsOnline())) {
        try {
          await deleteSale(existing.serverSaleId);
        } catch {
          // Best-effort - an orphaned server-side draft is harmless (it never posts, so it
          // never touches stock or the invoice/ledger); the local row is removed regardless.
        }
      }
      await discardPendingSale(id);
      await refresh();
    },
    [pendingSales, refresh],
  );

  const retrySale = useCallback(
    async (id: string) => {
      await retryPendingSale(id);
      await refresh();
      void syncNow();
    },
    [refresh, syncNow],
  );

  const saveDraftPayment = useCallback(
    async (
      customerId: string,
      customerName: string,
      amount: number,
      paymentMethod: PendingPaymentMethod,
      allocations: PendingPaymentAllocation[],
      extras?: {
        notes?: string | null;
        discountAmount?: number | null;
        relatedPaymentId?: string | null;
        paymentDate?: string | null;
        existingId?: string;
      },
    ) => {
      if (extras?.existingId) {
        await updatePendingPayment(
          extras.existingId,
          amount,
          paymentMethod,
          allocations,
          extras?.notes ?? null,
          extras?.discountAmount ?? null,
          extras?.relatedPaymentId ?? null,
          extras?.paymentDate ?? null,
        );
      } else {
        await createPendingPayment(
          customerId,
          customerName,
          amount,
          paymentMethod,
          allocations,
          extras?.notes ?? null,
          extras?.discountAmount ?? null,
          extras?.relatedPaymentId ?? null,
          extras?.paymentDate ?? null,
        );
      }
      await refresh();
      void syncNow();
    },
    [refresh, syncNow],
  );

  const postDraftPayment = useCallback(
    async (id: string) => {
      await markPaymentPosting(id);
      await refresh();
      void syncNow();
    },
    [refresh, syncNow],
  );

  const discardDraftPayment = useCallback(
    async (id: string) => {
      const existing = pendingPayments.find((payment) => payment.id === id);
      if (existing?.serverPaymentId && (await checkIsOnline())) {
        try {
          await deletePayment(existing.serverPaymentId);
        } catch {
          // Best-effort - an orphaned server-side draft is harmless (it never posts, so it
          // never touches an invoice or the customer ledger); the local row is removed regardless.
        }
      }
      await discardPendingPayment(id);
      await refresh();
    },
    [pendingPayments, refresh],
  );

  const retryPayment = useCallback(
    async (id: string) => {
      await retryPendingPayment(id);
      await refresh();
      void syncNow();
    },
    [refresh, syncNow],
  );

  const pendingCount = useMemo(
    () =>
      pendingSales.filter((sale) => sale.stage !== "DRAFT_SYNCED" && sale.stage !== "SYNCED").length +
      pendingPayments.filter((payment) => payment.stage !== "DRAFT_SYNCED" && payment.stage !== "SYNCED").length,
    [pendingSales, pendingPayments],
  );

  const value: SyncContextValue = {
    pendingSales,
    pendingPayments,
    isSyncing,
    isOnline,
    pendingCount,
    saveDraftSale,
    postDraftSale,
    discardDraftSale,
    saveDraftPayment,
    postDraftPayment,
    discardDraftPayment,
    syncNow,
    retrySale,
    retryPayment,
  };

  return <SyncContext.Provider value={value}>{children}</SyncContext.Provider>;
}

export function useSync(): SyncContextValue {
  const context = useContext(SyncContext);
  if (!context) {
    throw new Error("useSync must be used within a SyncProvider");
  }
  return context;
}
