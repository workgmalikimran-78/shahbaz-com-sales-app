import { useState } from "react";
import { Ionicons } from "@expo/vector-icons";
import { StyleSheet, Switch, Text, TextInput, TouchableOpacity, View } from "react-native";
import { searchCustomers } from "../api/customers";
import { useCart } from "../cart/CartContext";
import { useSync } from "../offline/SyncContext";
import { PaginatedFlatList } from "../components/PaginatedFlatList";
import { useDebouncedValue } from "../hooks/useDebouncedValue";
import { usePaginatedQuery } from "../hooks/usePaginatedQuery";
import type { Customer } from "../api/types";

export function CustomersScreen() {
  const [search, setSearch] = useState("");
  const [outstandingOnly, setOutstandingOnly] = useState(false);
  const debouncedSearch = useDebouncedValue(search);
  const { customer: selectedCustomer, setCustomer } = useCart();
  const { isOnline } = useSync();

  const { items, isLoading, isFetchingNextPage, isRefetching, hasNextPage, error, fetchNextPage, refetch } =
    usePaginatedQuery({
      queryKey: ["customers", debouncedSearch, outstandingOnly],
      queryFn: (page) =>
        searchCustomers(
          { search: debouncedSearch || undefined, hasOutstandingBalance: outstandingOnly || undefined },
          page,
        ),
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
          placeholder="Search by name, code, or mobile"
          value={search}
          onChangeText={setSearch}
        />
        <TouchableOpacity
          style={styles.syncButton}
          onPress={() => refetch()}
          disabled={isRefetching}
          accessibilityLabel="Sync customers"
        >
          <Ionicons name="sync" size={22} color={isRefetching ? "#aaa" : "#1565c0"} />
        </TouchableOpacity>
      </View>
      <View style={styles.filterRow}>
        <Text style={styles.filterLabel}>Outstanding balance only</Text>
        <Switch value={outstandingOnly} onValueChange={setOutstandingOnly} />
      </View>
      <PaginatedFlatList
        items={items}
        keyExtractor={(item) => item.id}
        renderItem={renderItem}
        isLoading={isLoading}
        isFetchingNextPage={isFetchingNextPage}
        isRefetching={isRefetching}
        hasNextPage={hasNextPage}
        error={error}
        onEndReached={fetchNextPage}
        onRefresh={refetch}
        isOnline={isOnline}
        emptyMessage="No customers found."
      />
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
  filterRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    backgroundColor: "#fff",
    borderRadius: 8,
    paddingHorizontal: 12,
    paddingVertical: 8,
    marginBottom: 12,
  },
  filterLabel: { fontSize: 14, color: "#333" },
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
});
