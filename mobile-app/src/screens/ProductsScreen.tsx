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
import { searchProducts } from "../api/products";
import { useCart } from "../cart/CartContext";
import type { Product } from "../api/types";

/**
 * Module 5 "Barcode Scanner" (real camera-based scanning via expo-camera/expo-barcode-scanner)
 * is not wired up yet - GET /api/v1/products/barcode/{barcode} already exists on the backend
 * (see api/products.ts getProductByBarcode) for when it is. This screen covers text search only.
 */
export function ProductsScreen() {
  const [search, setSearch] = useState("");
  const { addProduct, lines } = useCart();

  const { data, isLoading, isFetching, refetch } = useQuery({
    queryKey: ["products", search],
    queryFn: () => searchProducts(search),
  });

  function quantityInCart(productId: string): number {
    return lines.find((line) => line.product.id === productId)?.quantity ?? 0;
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
          placeholder="Search products by name or SKU"
          value={search}
          onChangeText={setSearch}
        />
        <TouchableOpacity
          style={styles.syncButton}
          onPress={() => refetch()}
          disabled={isFetching}
          accessibilityLabel="Sync products"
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
          ListEmptyComponent={<Text style={styles.empty}>No products found.</Text>}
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
  empty: { textAlign: "center", color: "#888", marginTop: 40 },
});
