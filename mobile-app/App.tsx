import { StatusBar } from "expo-status-bar";
import { DarkTheme, DefaultTheme, NavigationContainer } from "@react-navigation/native";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { SafeAreaProvider } from "react-native-safe-area-context";
import { AuthProvider } from "./src/auth/AuthContext";
import { CartProvider } from "./src/cart/CartContext";
import { SyncProvider } from "./src/offline/SyncContext";
import { RootNavigator } from "./src/navigation/RootNavigator";
import { ThemeProvider, useAppTheme } from "./src/theme";

const queryClient = new QueryClient({
  defaultOptions: {
    // Without this every screen refetches on every mount (React Query's default staleTime is
    // 0) - 30s keeps list screens feeling instant on repeat visits while still refreshing
    // reasonably often; SyncContext explicitly invalidates the relevant keys right after a
    // sync batch, so this doesn't delay seeing data you just created yourself.
    queries: { retry: 1, staleTime: 30_000, gcTime: 5 * 60_000 },
  },
});

function AppContent() {
  const { mode, colors } = useAppTheme();

  const navigationTheme = {
    ...(mode === "dark" ? DarkTheme : DefaultTheme),
    colors: {
      ...(mode === "dark" ? DarkTheme.colors : DefaultTheme.colors),
      primary: colors.primary,
      background: colors.background,
      card: colors.surface,
      text: colors.textPrimary,
      border: colors.border,
      notification: colors.error,
    },
  };

  return (
    <AuthProvider>
      <SyncProvider>
        <CartProvider>
          <NavigationContainer theme={navigationTheme}>
            <RootNavigator />
            <StatusBar style={mode === "dark" ? "light" : "dark"} />
          </NavigationContainer>
        </CartProvider>
      </SyncProvider>
    </AuthProvider>
  );
}

export default function App() {
  return (
    <ThemeProvider>
      <SafeAreaProvider>
        <QueryClientProvider client={queryClient}>
          <AppContent />
        </QueryClientProvider>
      </SafeAreaProvider>
    </ThemeProvider>
  );
}
