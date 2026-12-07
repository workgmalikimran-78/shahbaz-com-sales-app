import { useMemo, useState } from "react";
import { Ionicons } from "@expo/vector-icons";
import { StyleSheet, Switch, Text, TouchableOpacity, View } from "react-native";
import { searchCustomers } from "../api/customers";
import { useCart } from "../cart/CartContext";
import { useSync } from "../offline/SyncContext";
import { PaginatedFlatList } from "../components/PaginatedFlatList";
import { Card } from "../components/Card";
import { SearchField } from "../components/SearchField";
import { StatusBadge } from "../components/StatusBadge";
import { useDebouncedValue } from "../hooks/useDebouncedValue";
import { usePaginatedQuery } from "../hooks/usePaginatedQuery";
import { radius, spacing, useAppTheme, type AppColors, type AppTypography } from "../theme";
import type { Customer } from "../api/types";

export function CustomersScreen() {
  const [search, setSearch] = useState("");
  const [outstandingOnly, setOutstandingOnly] = useState(false);
  const debouncedSearch = useDebouncedValue(search);
  const { customer: selectedCustomer, setCustomer } = useCart();
  const { isOnline } = useSync();
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);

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
    const outstanding = Number(item.outstandingBalance);
    return (
      <TouchableOpacity onPress={() => setCustomer(isSelected ? null : item)} activeOpacity={0.75}>
        <Card style={[styles.row, isSelected && styles.rowSelected] as object}>
          <View style={styles.rowHeader}>
            <Text style={typography.cardTitle}>{item.name}</Text>
            {outstanding > 0 && <StatusBadge label={outstanding.toFixed(2)} tone="warning" />}
          </View>
          <Text style={typography.bodyMuted}>
            {item.customerCode}
            {item.mobile ? ` · ${item.mobile}` : ""}
          </Text>
          {isSelected && (
            <View style={styles.selectedTag}>
              <Ionicons name="checkmark-circle" size={14} color={colors.secondary} />
              <Text style={styles.selectedTagText}>Selected for cart</Text>
            </View>
          )}
        </Card>
      </TouchableOpacity>
    );
  }

  return (
    <View style={styles.container}>
      <SearchField
        value={search}
        onChangeText={setSearch}
        placeholder="Search by name, code, or mobile"
        rightAccessory={
          <TouchableOpacity
            style={styles.syncButton}
            onPress={() => refetch()}
            disabled={isRefetching}
            accessibilityLabel="Sync customers"
          >
            <Ionicons name="sync" size={20} color={isRefetching ? colors.disabled : colors.primary} />
          </TouchableOpacity>
        }
      />
      <View style={styles.filterRow}>
        <Text style={typography.body}>Outstanding balance only</Text>
        <Switch
          value={outstandingOnly}
          onValueChange={setOutstandingOnly}
          trackColor={{ true: colors.primary, false: colors.border }}
        />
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
  filterRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    backgroundColor: colors.surface,
    borderRadius: radius.md,
    paddingHorizontal: spacing.md,
    paddingVertical: spacing.sm + 2,
    marginBottom: spacing.md,
  },
  row: { marginBottom: spacing.sm },
  rowSelected: { borderWidth: 2, borderColor: colors.secondary },
  rowHeader: { flexDirection: "row", justifyContent: "space-between", alignItems: "flex-start", marginBottom: 2 },
  selectedTag: { flexDirection: "row", alignItems: "center", gap: 4, marginTop: spacing.xs },
  selectedTagText: { color: colors.secondary, fontWeight: "600", fontSize: 12 },
});
