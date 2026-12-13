import { useMemo } from "react";
import { ScrollView, StyleSheet, Text, TouchableOpacity, View } from "react-native";
import { useQuery } from "@tanstack/react-query";
import { Ionicons } from "@expo/vector-icons";
import { useNavigation } from "@react-navigation/native";
import type { BottomTabNavigationProp } from "@react-navigation/bottom-tabs";
import { useCart } from "../cart/CartContext";
import { useAuth } from "../auth/AuthContext";
import { getSalesSummary } from "../api/sales";
import { listInvoices } from "../api/invoices";
import { listPayments } from "../api/payments";
import { AppHeader } from "../components/AppHeader";
import { Card, SummaryCard } from "../components/Card";
import { EmptyState } from "../components/EmptyState";
import { StatusBadge, invoiceStatusTone } from "../components/StatusBadge";
import type { MainTabParamList } from "../navigation/MainTabs";
import { radius, spacing, useAppTheme, type AppColors, type AppTypography } from "../theme";

function startOfToday(): string {
  const now = new Date();
  return new Date(now.getFullYear(), now.getMonth(), now.getDate()).toISOString();
}

function startOfMonth(): string {
  const now = new Date();
  return new Date(now.getFullYear(), now.getMonth(), 1).toISOString();
}

function money(value: number | string | undefined): string {
  return Number(value ?? 0).toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

type Nav = BottomTabNavigationProp<MainTabParamList>;

export function DashboardScreen() {
  const { user } = useAuth();
  const { lines, grandTotal } = useCart();
  const navigation = useNavigation<Nav>();
  const nowIso = useMemo(() => new Date().toISOString(), []);
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);

  const todaySummary = useQuery({
    queryKey: ["sales", "summary", "today", user?.id],
    queryFn: () => getSalesSummary(user!.id, startOfToday(), nowIso),
    enabled: Boolean(user),
  });

  const monthSummary = useQuery({
    queryKey: ["sales", "summary", "month", user?.id],
    queryFn: () => getSalesSummary(user!.id, startOfMonth(), nowIso),
    enabled: Boolean(user),
  });

  // "assignedSalesmanId" exists on Customer but isn't actually used for day-to-day assignment
  // in this business (most customers have it unset) - so "mine" is derived from who this
  // salesman has actually invoiced instead, which is both more meaningful and avoids relying on
  // a field the real data doesn't populate. One generous fetch of this salesman's own invoices
  // covers both "recent" (sliced client-side) and the aggregate figures below.
  const myInvoicesQuery = useQuery({
    queryKey: ["invoices", "mine-all", user?.id],
    queryFn: () => listInvoices({ salesmanId: user?.id, sort: "createdAt,desc" }, 0, 500),
    enabled: Boolean(user),
  });

  const myInvoices = useMemo(() => myInvoicesQuery.data?.content ?? [], [myInvoicesQuery.data]);
  const recentInvoices = useMemo(() => myInvoices.slice(0, 5), [myInvoices]);

  const recentPaymentsQuery = useQuery({
    queryKey: ["payments", "recent", user?.id],
    queryFn: () => listPayments({ receivedByUserId: user?.id, sort: "receivedAt,desc" }, 0, 5),
    enabled: Boolean(user),
  });

  const totalOutstanding = useMemo(
    () => myInvoices.reduce((sum, inv) => sum + Number(inv.balanceDue), 0),
    [myInvoices],
  );
  const myCustomerCount = useMemo(() => new Set(myInvoices.map((inv) => inv.customerId)).size, [myInvoices]);

  return (
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      <AppHeader title={`Welcome, ${user?.fullName ?? ""}`} subtitle={(user?.roles ?? []).join(" · ")} />

      <View style={styles.grid}>
        <SummaryCard
          label="Today's Sales"
          value={`${todaySummary.data?.count ?? 0}`}
          subvalue={`Total ${money(todaySummary.data?.totalAmount)}`}
        />
        <SummaryCard
          label="This Month"
          value={`${monthSummary.data?.count ?? 0}`}
          subvalue={`Total ${money(monthSummary.data?.totalAmount)}`}
        />
        <SummaryCard
          label="My Outstanding"
          value={money(totalOutstanding)}
          tone={totalOutstanding > 0 ? "warning" : "success"}
        />
        <SummaryCard label="My Customers" value={`${myCustomerCount}`} />
      </View>

      <View style={styles.quickActions}>
        <QuickAction
          icon="cube-outline"
          label="Products"
          onPress={() => navigation.navigate("More", { screen: "Products" })}
        />
        <QuickAction
          icon="people-outline"
          label="Customers"
          onPress={() => navigation.navigate("More", { screen: "Customers" })}
        />
        <QuickAction
          icon="time-outline"
          label="History"
          onPress={() => navigation.navigate("More", { screen: "History" })}
        />
      </View>

      {lines.length > 0 && (
        <Card style={styles.cartCard}>
          <Text style={typography.sectionTitle}>Current Invoice</Text>
          <Text style={typography.financialValue}>{money(grandTotal)}</Text>
          <Text style={typography.bodyMuted}>{lines.length} item(s) ready to post</Text>
        </Card>
      )}

      <Text style={styles.sectionHeading}>Recent Invoices</Text>
      <Card style={styles.listCard}>
        {recentInvoices.length === 0 ? (
          <EmptyState icon="document-text-outline" title="No invoices yet" />
        ) : (
          recentInvoices.map((invoice) => (
            <View key={invoice.id} style={styles.listRow}>
              <View style={styles.listRowText}>
                <Text style={typography.cardTitle}>{invoice.invoiceNumber}</Text>
                <Text style={typography.bodyMuted}>{invoice.customerName}</Text>
              </View>
              <View style={styles.listRowEnd}>
                <Text style={typography.financialValue}>{money(invoice.totalAmount)}</Text>
                <StatusBadge label={invoice.status} tone={invoiceStatusTone(invoice.status)} />
              </View>
            </View>
          ))
        )}
      </Card>

      <Text style={styles.sectionHeading}>Recent Payments</Text>
      <Card style={[styles.listCard, styles.lastCard]}>
        {(recentPaymentsQuery.data?.content ?? []).length === 0 ? (
          <EmptyState icon="cash-outline" title="No payments yet" />
        ) : (
          recentPaymentsQuery.data?.content.map((payment) => (
            <View key={payment.id} style={styles.listRow}>
              <View style={styles.listRowText}>
                <Text style={typography.cardTitle}>{payment.customerName}</Text>
                <Text style={typography.bodyMuted}>{payment.paymentMethod.replace("_", " ")}</Text>
              </View>
              <Text style={typography.financialValue}>{money(payment.amount)}</Text>
            </View>
          ))
        )}
      </Card>
    </ScrollView>
  );
}

function QuickAction({
  icon,
  label,
  onPress,
  badge,
}: {
  icon: keyof typeof Ionicons.glyphMap;
  label: string;
  onPress: () => void;
  badge?: number;
}) {
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);
  return (
    <TouchableOpacity style={styles.quickAction} onPress={onPress} activeOpacity={0.75}>
      <View style={styles.quickActionIcon}>
        <Ionicons name={icon} size={22} color={colors.primary} />
        {Boolean(badge) && (
          <View style={styles.quickActionBadge}>
            <Text style={styles.quickActionBadgeText}>{badge}</Text>
          </View>
        )}
      </View>
      <Text style={styles.quickActionLabel}>{label}</Text>
    </TouchableOpacity>
  );
}

const makeStyles = (colors: AppColors, typography: AppTypography) => StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  content: { padding: spacing.lg },
  grid: { flexDirection: "row", flexWrap: "wrap", gap: spacing.md, marginBottom: spacing.lg },
  quickActions: { flexDirection: "row", flexWrap: "wrap", marginBottom: spacing.lg },
  quickAction: { alignItems: "center", width: "20%", marginBottom: spacing.sm },
  quickActionIcon: {
    width: 52,
    height: 52,
    borderRadius: radius.md,
    backgroundColor: colors.secondaryLight,
    alignItems: "center",
    justifyContent: "center",
    marginBottom: spacing.xs,
  },
  quickActionBadge: {
    position: "absolute",
    top: -4,
    right: -4,
    backgroundColor: colors.error,
    borderRadius: radius.pill,
    minWidth: 18,
    height: 18,
    alignItems: "center",
    justifyContent: "center",
    paddingHorizontal: 4,
  },
  quickActionBadgeText: { color: colors.textInverse, fontSize: 10, fontWeight: "700" },
  quickActionLabel: { ...typography.caption, fontWeight: "600" },
  cartCard: { marginBottom: spacing.lg },
  sectionHeading: { ...typography.sectionTitle, marginBottom: spacing.sm },
  listCard: { marginBottom: spacing.lg, padding: spacing.md },
  lastCard: { marginBottom: spacing.xl },
  listRow: {
    flexDirection: "row",
    justifyContent: "space-between",
    alignItems: "center",
    paddingVertical: spacing.sm,
    borderBottomWidth: 1,
    borderBottomColor: colors.border,
  },
  listRowText: { flex: 1, paddingRight: spacing.sm },
  listRowEnd: { alignItems: "flex-end", gap: spacing.xs },
});
