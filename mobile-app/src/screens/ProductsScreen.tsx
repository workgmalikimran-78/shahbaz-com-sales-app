import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Ionicons } from "@expo/vector-icons";
import { ScrollView, StyleSheet, Switch, Text, TextInput, TouchableOpacity, View } from "react-native";
import { listProductCategories, searchProducts } from "../api/products";
import { useCart } from "../cart/CartContext";
import { useSync } from "../offline/SyncContext";
import { PaginatedFlatList } from "../components/PaginatedFlatList";
import { useDebouncedValue } from "../hooks/useDebouncedValue";
import { usePaginatedQuery } from "../hooks/usePaginatedQuery";
import type { Product } from "../api/types";

type SortKey = "name" | "salePrice" | "availableStock";
const SORT_OPTIONS: { key: SortKey; label: string }[] = [
  { key: "name", label: "Name" },
  { key: "salePrice", label: "Price" },
  { key: "availableStock", label: "Stock" },
];

/**
 * Module 5 "Barcode Scanner" (real camera-based scanning via expo-camera/expo-barcode-scanner)
 * is not wired up yet - GET /api/v1/products/barcode/{barcode} already exists on the backend
 * (see api/products.ts getProductByBarcode) for when it is. This screen covers text search only.
 */
export function ProductsScreen() {
  const [search, setSearch] = useState("");
  const [categoryId, setCategoryId] = useState<string | undefined>(undefined);
  const [inStockOnly, setInStockOnly] = useState(false);
  const [sortKey, setSortKey] = useState<SortKey | null>(null);
  const [sortAscending, setSortAscending] = useState(true);
  const debouncedSearch = useDebouncedValue(search);
  const { addProduct, lines } = useCart();
  const { isOnline } = useSync();

  const categoriesQuery = useQuery({
    queryKey: ["productCategories"],
    queryFn: listProductCategories,
    staleTime: 10 * 60_000,
  });

  const sort = sortKey ? `${sortKey},${sortAscending ? "asc" : "desc"}` : undefined;

  const { items, isLoading, isFetchingNextPage, isRefetching, hasNextPage, error, fetchNextPage, refetch } =
    usePaginatedQuery({
      queryKey: ["products", debouncedSearch, categoryId, inStockOnly, sort],
      queryFn: (page) =>
        searchProducts(
          { search: debouncedSearch || undefined, categoryId, inStockOnly: inStockOnly || undefined, sort },
          page,
        ),
    });

  function quantityInCart(productId: string): number {
    return lines.find((line) => line.product.id === productId)?.quantity ?? 0;
  }

  function toggleSort(key: SortKey) {
    if (sortKey === key) {
      setSortAscending((asc) => !asc);
    } else {
      setSortKey(key);
      setSortAscending(true);
    }
  }

  function renderItem({ item }: { item: Product }) {
    const qty = quantityInCart(item.id);
    return (
      <View style={styles.row}>
        <View style={styles.info}>
          <Text style={styles.name}>{item.name}</Text>
          <Text style={styles.meta}>
            {item.sku} · {item.salePrice} / {item.uom}
          </Text>
          {item.categoryName && <Text style={styles.meta}>{item.categoryName}</Text>}
        </View>
        <TouchableOpacity style={styles.addButton} onPress={() => addProduct(item)}>
          <Text style={styles.addButtonText}>{qty > 0 ? `In cart: ${qty}` : "Add"}</Text>
        </TouchableOpacity>
      </View>
    );
  }

  return (
    <View style={styles.container}>
      <View style={styles.searchRow}>
        <TextInput
          style={styles.search}
          placeholder="Search by name, SKU, or barcode"
          value={search}
          onChangeText={setSearch}
        />
        <TouchableOpacity
          style={styles.syncButton}
          onPress={() => refetch()}
          disabled={isRefetching}
          accessibilityLabel="Sync products"
        >
          <Ionicons name="sync" size={22} color={isRefetching ? "#aaa" : "#1565c0"} />
        </TouchableOpacity>
      </View>

      <ScrollView
        horizontal
        showsHorizontalScrollIndicator={false}
        style={styles.chipRow}
        contentContainerStyle={styles.chipRowContent}
      >
        <TouchableOpacity
          style={[styles.chip, categoryId === undefined && styles.chipActive]}
          onPress={() => setCategoryId(undefined)}
        >
          <Text style={[styles.chipText, categoryId === undefined && styles.chipTextActive]}>All categories</Text>
        </TouchableOpacity>
        {(categoriesQuery.data ?? []).map((category) => (
          <TouchableOpacity
            key={category.id}
            style={[styles.chip, categoryId === category.id && styles.chipActive]}
            onPress={() => setCategoryId(categoryId === category.id ? undefined : category.id)}
          >
            <Text style={[styles.chipText, categoryId === category.id && styles.chipTextActive]}>
              {category.name}
            </Text>
          </TouchableOpacity>
        ))}
      </ScrollView>

      <View style={styles.filterRow}>
        <View style={styles.sortRow}>
          {SORT_OPTIONS.map((option) => (
            <TouchableOpacity
              key={option.key}
              style={[styles.chip, sortKey === option.key && styles.chipActive]}
              onPress={() => toggleSort(option.key)}
            >
              <Text style={[styles.chipText, sortKey === option.key && styles.chipTextActive]}>
                {option.label}
                {sortKey === option.key ? (sortAscending ? " ↑" : " ↓") : ""}
              </Text>
            </TouchableOpacity>
          ))}
        </View>
        <View style={styles.inStockRow}>
          <Text style={styles.filterLabel}>In stock only</Text>
          <Switch value={inStockOnly} onValueChange={setInStockOnly} />
        </View>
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
        emptyMessage="No products found."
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
  chipRow: { marginBottom: 8, maxHeight: 36 },
  chipRowContent: { alignItems: "center" },
  chip: {
    backgroundColor: "#fff",
    borderRadius: 16,
    borderWidth: 1,
    borderColor: "#ddd",
    paddingHorizontal: 12,
    paddingVertical: 6,
    marginRight: 8,
  },
  chipActive: { backgroundColor: "#1565c0", borderColor: "#1565c0" },
  chipText: { fontSize: 12, color: "#333" },
  chipTextActive: { color: "#fff", fontWeight: "600" },
  filterRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    marginBottom: 12,
  },
  sortRow: { flexDirection: "row", gap: 8 },
  inStockRow: { flexDirection: "row", alignItems: "center", gap: 6 },
  filterLabel: { fontSize: 13, color: "#333" },
  row: {
    backgroundColor: "#fff",
    borderRadius: 8,
    padding: 12,
    marginBottom: 8,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
  },
  info: { flex: 1, paddingRight: 12 },
  name: { fontSize: 16, fontWeight: "600" },
  meta: { fontSize: 13, color: "#666", marginTop: 2 },
  addButton: {
    backgroundColor: "#1565c0",
    borderRadius: 8,
    paddingVertical: 8,
    paddingHorizontal: 14,
  },
  addButtonText: { color: "#fff", fontWeight: "600" },
});
