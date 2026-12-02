import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Ionicons } from "@expo/vector-icons";
import {
  ActivityIndicator,
  FlatList,
  StyleSheet,
  Text,
  TextInput,
  TouchableOpacity,
  View,
} from "react-native";
import { searchCustomers } from "../api/customers";
import { useCart } from "../cart/CartContext";
import type { Customer } from "../api/types";

export function CustomersScreen() {
  const [search, setSearch] = useState("");
  const { customer: selectedCustomer, setCustomer } = useCart();

  const { data, isLoading, isFetching, refetch } = useQuery({
    queryKey: ["customers", search],
    queryFn: () => searchCustomers(search),
  });

  function renderItem({ item }: { item: Customer }) {
    const isSelected = selectedCustomer?.id === item.id;
    return (
      <TouchableOpacity
        style={[styles.row, isSelected && styles.rowSelected]}
        onPress={() => setCustomer(isSelected ? null : item)}
      >
        <Text style={styles.name}>{item.name}</Text>
        <Text style={styles.meta}>
          {item.customerCode} {item.mobile ? `· ${item.mobile}` : ""}
        </Text>
        <Text style={styles.meta}>Outstanding: {item.outstandingBalance}</Text>
        {isSelected && <Text style={styles.selectedTag}>Selected for cart</Text>}
      </TouchableOpacity>
    );
  }

  return (
    <View style={styles.container}>
      <View style={styles.searchRow}>
        <TextInput
          style={styles.search}
          placeholder="Search customers by name"
          value={search}
          onChangeText={setSearch}
        />
        <TouchableOpacity
          style={styles.syncButton}
          onPress={() => refetch()}
          disabled={isFetching}
          accessibilityLabel="Sync customers"
        >
          <Ionicons name="sync" size={22} color={isFetching ? "#aaa" : "#1565c0"} />
        </TouchableOpacity>
      </View>
      {isLoading ? (
        <ActivityIndicator style={styles.loader} />
      ) : (
        <FlatList
          data={data?.content ?? []}
          keyExtractor={(item) => item.id}
          renderItem={renderItem}
          refreshing={isFetching}
          onRefresh={() => refetch()}
          ListEmptyComponent={<Text style={styles.empty}>No customers found.</Text>}
        />
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: "#f4f6f8", padding: 16 },
  searchRow: { flexDirection: "row", alignItems: "center", gap: 8, marginBottom: 12 },
  search: {
    flex: 1,
    backgroundColor: "#fff",
    borderRadius: 8,
    borderWidth: 1,
    borderColor: "#ddd",
    paddingHorizontal: 12,
    paddingVertical: 10,
  },
  syncButton: {
    width: 42,
    height: 42,
    borderRadius: 8,
    backgroundColor: "#fff",
    borderWidth: 1,
    borderColor: "#ddd",
    alignItems: "center",
    justifyContent: "center",
  },
  loader: { marginTop: 40 },
  row: {
    backgroundColor: "#fff",
    borderRadius: 8,
    padding: 12,
    marginBottom: 8,
  },
  rowSelected: { borderWidth: 2, borderColor: "#1565c0" },
  name: { fontSize: 16, fontWeight: "600" },
  meta: { fontSize: 13, color: "#666", marginTop: 2 },
  selectedTag: { fontSize: 12, color: "#1565c0", fontWeight: "600", marginTop: 4 },
  empty: { textAlign: "center", color: "#888", marginTop: 40 },
});
