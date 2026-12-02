import { ScrollView, StyleSheet, Text, TouchableOpacity, View } from "react-native";
import { useQuery } from "@tanstack/react-query";
import { useCart } from "../cart/CartContext";
import { useAuth } from "../auth/AuthContext";
import { getSalesSummary } from "../api/sales";

function startOfToday(): string {
  const now = new Date();
  return new Date(now.getFullYear(), now.getMonth(), now.getDate()).toISOString();
}

export function DashboardScreen() {
  const { user, logout } = useAuth();
  const { lines, grandTotal } = useCart();

  // Server-computed aggregate (COUNT/SUM over ALL of today's POSTED sales for this salesman,
  // not just whatever page happens to be in a fetched list) - correct regardless of how many
  // sales have been posted today, unlike pulling a page of rows and summing client-side.
  const { data: summary } = useQuery({
    queryKey: ["sales", "summary", user?.id],
    queryFn: () => getSalesSummary(user!.id, startOfToday(), new Date().toISOString()),
    enabled: Boolean(user),
  });

  return (
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      <Text style={styles.greeting}>Welcome, {user?.fullName}</Text>
      <Text style={styles.subtext}>Roles: {user?.roles.join(", ")}</Text>

      <View style={styles.card}>
        <Text style={styles.cardLabel}>Today's posted sales</Text>
        <Text style={styles.cardValue}>{summary?.count ?? 0} sale(s)</Text>
        <Text style={styles.cardSubvalue}>Total: {Number(summary?.totalAmount ?? 0).toFixed(2)}</Text>
      </View>

      <View style={styles.card}>
        <Text style={styles.cardLabel}>Current cart</Text>
        <Text style={styles.cardValue}>{lines.length} item(s)</Text>
        <Text style={styles.cardSubvalue}>Total: {grandTotal.toFixed(2)}</Text>
      </View>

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
  logoutButton: {
    borderWidth: 1,
    borderColor: "#c62828",
    borderRadius: 8,
    paddingVertical: 12,
    alignItems: "center",
  },
  logoutText: { color: "#c62828", fontWeight: "600" },
});
