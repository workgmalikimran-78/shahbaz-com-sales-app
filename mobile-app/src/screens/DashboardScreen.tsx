import { useMemo } from "react";
import { ScrollView, StyleSheet, Text, TouchableOpacity, View } from "react-native";
import { useQuery } from "@tanstack/react-query";
import { useCart } from "../cart/CartContext";
import { useAuth } from "../auth/AuthContext";
import { listRecentSales } from "../api/sales";

function isToday(isoTimestamp: string | null): boolean {
  if (!isoTimestamp) {
    return false;
  }
  const date = new Date(isoTimestamp);
  const now = new Date();
  return (
    date.getFullYear() === now.getFullYear() &&
    date.getMonth() === now.getMonth() &&
    date.getDate() === now.getDate()
  );
}

export function DashboardScreen() {
  const { user, logout } = useAuth();
  const { lines, grandTotal } = useCart();

  const { data } = useQuery({
    queryKey: ["sales", "recent"],
    queryFn: () => listRecentSales(),
    enabled: Boolean(user),
  });

  const todaysSales = useMemo(() => {
    const postedToday = (data?.content ?? []).filter(
      (sale) => sale.salesmanId === user?.id && sale.status === "POSTED" && isToday(sale.postedAt),
    );
    const total = postedToday.reduce((sum, sale) => sum + Number(sale.grandTotal), 0);
    return { count: postedToday.length, total };
  }, [data, user?.id]);

  return (
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      <Text style={styles.greeting}>Welcome, {user?.fullName}</Text>
      <Text style={styles.subtext}>Roles: {user?.roles.join(", ")}</Text>

      <View style={styles.card}>
        <Text style={styles.cardLabel}>Today's posted sales</Text>
        <Text style={styles.cardValue}>{todaysSales.count} sale(s)</Text>
        <Text style={styles.cardSubvalue}>Total: {todaysSales.total.toFixed(2)}</Text>
      </View>

      <View style={styles.card}>
        <Text style={styles.cardLabel}>Current cart</Text>
        <Text style={styles.cardValue}>{lines.length} item(s)</Text>
        <Text style={styles.cardSubvalue}>Total: {grandTotal.toFixed(2)}</Text>
      </View>

      <Text style={styles.note}>
        "Today's posted sales" checks the most recent 50 sales system-wide and filters to this
        salesman's POSTED sales from today - if you've posted more than 50 sales system-wide
        today, this count may be incomplete (no dedicated summary endpoint exists yet).
      </Text>

      <TouchableOpacity style={styles.logoutButton} onPress={() => logout()}>
        <Text style={styles.logoutText}>Log out</Text>
      </TouchableOpacity>
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: "#f4f6f8" },
  content: { padding: 20 },
  greeting: { fontSize: 22, fontWeight: "600" },
  subtext: { fontSize: 14, color: "#666", marginTop: 4, marginBottom: 20 },
  card: {
    backgroundColor: "#fff",
    borderRadius: 12,
    padding: 16,
    marginBottom: 16,
  },
  cardLabel: { fontSize: 12, color: "#888", textTransform: "uppercase" },
  cardValue: { fontSize: 24, fontWeight: "700", marginTop: 4 },
  cardSubvalue: { fontSize: 14, color: "#444", marginTop: 2 },
  note: { fontSize: 13, color: "#888", marginBottom: 24 },
  logoutButton: {
    borderWidth: 1,
    borderColor: "#c62828",
    borderRadius: 8,
    paddingVertical: 12,
    alignItems: "center",
  },
  logoutText: { color: "#c62828", fontWeight: "600" },
});
