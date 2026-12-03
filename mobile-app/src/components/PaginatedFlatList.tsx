import type { ReactElement } from "react";
import { ActivityIndicator, FlatList, RefreshControl, StyleSheet, Text, TouchableOpacity, View } from "react-native";
import type { ListRenderItem } from "react-native";
import { extractErrorMessage } from "../api/client";

interface PaginatedFlatListProps<T> {
  items: T[];
  renderItem: ListRenderItem<T>;
  keyExtractor: (item: T) => string;
  isLoading: boolean;
  isFetchingNextPage: boolean;
  isRefetching: boolean;
  hasNextPage: boolean;
  error: unknown;
  onEndReached: () => void;
  onRefresh: () => void;
  isOnline?: boolean;
  emptyMessage?: string;
  ListHeaderComponent?: ReactElement;
}

/**
 * Shared infinite-scroll FlatList for every paginated list screen (Customers, Products,
 * History): bottom loading spinner, pull-to-refresh, empty state, and an error state with a
 * Retry button, so each screen only has to supply its own query/filter state and item renderer.
 */
export function PaginatedFlatList<T>({
  items,
  renderItem,
  keyExtractor,
  isLoading,
  isFetchingNextPage,
  isRefetching,
  hasNextPage,
  error,
  onEndReached,
  onRefresh,
  isOnline = true,
  emptyMessage = "No results found.",
  ListHeaderComponent,
}: PaginatedFlatListProps<T>) {
  if (isLoading) {
    return <ActivityIndicator style={styles.loader} />;
  }

  if (error && items.length === 0) {
    return (
      <View style={styles.errorContainer}>
        <Text style={styles.errorText}>{extractErrorMessage(error)}</Text>
        <TouchableOpacity style={styles.retryButton} onPress={onRefresh}>
          <Text style={styles.retryText}>Retry</Text>
        </TouchableOpacity>
      </View>
    );
  }

  return (
    <View style={styles.container}>
      {!isOnline && (
        <View style={styles.offlineBanner}>
          <Text style={styles.offlineText}>Offline - showing the last data loaded.</Text>
        </View>
      )}
      <FlatList
        data={items}
        keyExtractor={keyExtractor}
        renderItem={renderItem}
        refreshControl={<RefreshControl refreshing={isRefetching} onRefresh={onRefresh} />}
        onEndReached={onEndReached}
        onEndReachedThreshold={0.4}
        ListEmptyComponent={<Text style={styles.empty}>{emptyMessage}</Text>}
        ListHeaderComponent={ListHeaderComponent}
        ListFooterComponent={
          isFetchingNextPage ? (
            <ActivityIndicator style={styles.footerLoader} />
          ) : !hasNextPage && items.length > 0 ? (
            <Text style={styles.endOfList}>End of list</Text>
          ) : undefined
        }
      />
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1 },
  loader: { marginTop: 40 },
  footerLoader: { marginVertical: 16 },
  endOfList: { textAlign: "center", color: "#aaa", marginVertical: 16, fontSize: 12 },
  empty: { textAlign: "center", color: "#888", marginTop: 40 },
  errorContainer: { flex: 1, alignItems: "center", justifyContent: "center", padding: 24 },
  errorText: { textAlign: "center", color: "#c62828", marginBottom: 12 },
  retryButton: {
    backgroundColor: "#1565c0",
    borderRadius: 8,
    paddingHorizontal: 20,
    paddingVertical: 10,
  },
  retryText: { color: "#fff", fontWeight: "600" },
  offlineBanner: { backgroundColor: "#fff3cd", padding: 8 },
  offlineText: { textAlign: "center", color: "#856404", fontSize: 12 },
});
