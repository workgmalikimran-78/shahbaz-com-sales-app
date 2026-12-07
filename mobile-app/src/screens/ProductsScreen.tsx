import { useMemo, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Ionicons } from "@expo/vector-icons";
import { ScrollView, StyleSheet, Switch, Text, TouchableOpacity, View } from "react-native";
import { listProductCategories, searchProducts } from "../api/products";
import { useCart } from "../cart/CartContext";
import { useSync } from "../offline/SyncContext";
import { PaginatedFlatList } from "../components/PaginatedFlatList";
import { Card } from "../components/Card";
import { Chip } from "../components/Chip";
import { SearchField } from "../components/SearchField";
import { StatusBadge } from "../components/StatusBadge";
import { useDebouncedValue } from "../hooks/useDebouncedValue";
import { usePaginatedQuery } from "../hooks/usePaginatedQuery";
import { radius, spacing, useAppTheme, type AppColors, type AppTypography } from "../theme";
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
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);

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
      <Card style={styles.row}>
        <View style={styles.info}>
          <Text style={typography.cardTitle}>{item.name}</Text>
          <Text style={typography.bodyMuted}>
            {item.sku} · {item.salePrice} / {item.uom}
          </Text>
          {item.categoryName && <StatusBadge label={item.categoryName} tone="info" />}
        </View>
        <TouchableOpacity style={[styles.addButton, qty > 0 && styles.addButtonActive]} onPress={() => addProduct(item)}>
          <Ionicons name={qty > 0 ? "checkmark" : "add"} size={16} color={colors.textInverse} />
          <Text style={styles.addButtonText}>{qty > 0 ? `In cart: ${qty}` : "Add"}</Text>
        </TouchableOpacity>
      </Card>
    );
  }

  return (
    <View style={styles.container}>
      <SearchField
        value={search}
        onChangeText={setSearch}
        placeholder="Search by name, SKU, or barcode"
        rightAccessory={
          <TouchableOpacity
            style={styles.syncButton}
            onPress={() => refetch()}
            disabled={isRefetching}
            accessibilityLabel="Sync products"
          >
            <Ionicons name="sync" size={20} color={isRefetching ? colors.disabled : colors.primary} />
          </TouchableOpacity>
        }
      />

      <ScrollView horizontal showsHorizontalScrollIndicator={false} style={styles.chipRow} contentContainerStyle={styles.chipRowContent}>
        <Chip label="All categories" active={categoryId === undefined} onPress={() => setCategoryId(undefined)} />
        {(categoriesQuery.data ?? []).map((category) => (
          <Chip
            key={category.id}
            label={category.name}
            active={categoryId === category.id}
            onPress={() => setCategoryId(categoryId === category.id ? undefined : category.id)}
          />
        ))}
      </ScrollView>

      <View style={styles.filterRow}>
        <View style={styles.sortRow}>
          {SORT_OPTIONS.map((option) => (
            <Chip
              key={option.key}
              label={`${option.label}${sortKey === option.key ? (sortAscending ? " ↑" : " ↓") : ""}`}
              active={sortKey === option.key}
              onPress={() => toggleSort(option.key)}
            />
          ))}
        </View>
        <View style={styles.inStockRow}>
          <Text style={typography.caption}>In stock only</Text>
          <Switch value={inStockOnly} onValueChange={setInStockOnly} trackColor={{ true: colors.primary, false: colors.border }} />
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

const makeStyles = (colors: AppColors, typography: AppTypography) => StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background, padding: spacing.lg },
  syncButton: {
    width: 44,
    height: 44,
    borderRadius: radius.md,
    backgroundColor: colors.surface,
    borderWidth: 1,
    borderColor: colors.border,
    alignItems: "center",
    justifyContent: "center",
  },
  chipRow: { marginBottom: spacing.sm, maxHeight: 40 },
  chipRowContent: { alignItems: "center" },
  filterRow: { flexDirection: "row", alignItems: "center", justifyContent: "space-between", marginBottom: spacing.md },
  sortRow: { flexDirection: "row" },
  inStockRow: { flexDirection: "row", alignItems: "center", gap: spacing.xs },
  row: { marginBottom: spacing.sm, flexDirection: "row", alignItems: "center", justifyContent: "space-between" },
  info: { flex: 1, paddingRight: spacing.md, gap: 4 },
  addButton: {
    flexDirection: "row",
    alignItems: "center",
    gap: 4,
    backgroundColor: colors.primary,
    borderRadius: radius.md,
    paddingVertical: spacing.sm,
    paddingHorizontal: spacing.md,
  },
  addButtonActive: { backgroundColor: colors.success },
  addButtonText: { color: colors.textInverse, fontWeight: "600", fontSize: 13 },
});
