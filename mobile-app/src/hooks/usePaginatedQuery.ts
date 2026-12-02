import { useInfiniteQuery } from "@tanstack/react-query";
import { useMemo } from "react";
import type { Page } from "../api/types";

interface UsePaginatedQueryOptions<T> {
  queryKey: readonly unknown[];
  queryFn: (page: number) => Promise<Page<T>>;
  enabled?: boolean;
}

interface UsePaginatedQueryResult<T> {
  items: T[];
  isLoading: boolean;
  isFetchingNextPage: boolean;
  isRefetching: boolean;
  hasNextPage: boolean;
  error: unknown;
  fetchNextPage: () => void;
  refetch: () => void;
}

/**
 * Wraps React Query's useInfiniteQuery over this backend's standard `Page<T>` shape
 * (content + page.number/totalPages - no `hasNext` field, so that's computed here). Every
 * paginated list screen (Customers, Products, History) uses this instead of its own
 * page-tracking state, so "don't fetch the next page twice" and "reset to page 0 when a
 * filter changes" (via queryKey including the filters) are solved once, not per screen.
 */
export function usePaginatedQuery<T>({
  queryKey,
  queryFn,
  enabled = true,
}: UsePaginatedQueryOptions<T>): UsePaginatedQueryResult<T> {
  const query = useInfiniteQuery({
    queryKey,
    queryFn: ({ pageParam }) => queryFn(pageParam),
    initialPageParam: 0,
    getNextPageParam: (lastPage) =>
      lastPage.page.number + 1 < lastPage.page.totalPages ? lastPage.page.number + 1 : undefined,
    enabled,
  });

  const items = useMemo(() => query.data?.pages.flatMap((page) => page.content) ?? [], [query.data]);

  return {
    items,
    isLoading: query.isLoading,
    isFetchingNextPage: query.isFetchingNextPage,
    isRefetching: query.isRefetching && !query.isFetchingNextPage,
    hasNextPage: Boolean(query.hasNextPage),
    error: query.error,
    fetchNextPage: () => {
      // Belt-and-suspenders on top of React Query's own in-flight dedup - makes the "no
      // duplicate requests near the bottom of the list" guarantee explicit at the call site.
      if (!query.isFetchingNextPage && query.hasNextPage) {
        void query.fetchNextPage();
      }
    },
    refetch: () => void query.refetch(),
  };
}
