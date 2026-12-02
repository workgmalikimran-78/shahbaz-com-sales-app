import { useQuery } from "@tanstack/react-query";
import { Card, CardContent, Grid, List, ListItem, ListItemText, Typography } from "@mui/material";
import { useAuth } from "../auth/AuthContext";
import { listCustomers } from "../api/customers";
import { listProducts } from "../api/products";
import { listWarehouses } from "../api/warehouses";
import { listInventory } from "../api/inventory";
import { getCompanySettings } from "../api/settings";
import {
  daysAgo,
  getLowStockProducts,
  getReceivablesAging,
  getSalesSummary,
  getTopProducts,
  today,
} from "../api/reports";

function useCount(key: string, fetcher: () => Promise<{ page: { totalElements: number } }>) {
  return useQuery({ queryKey: [key, "count"], queryFn: fetcher });
}

export function DashboardPage() {
  const { user } = useAuth();
  const { data: settings } = useQuery({ queryKey: ["settings"], queryFn: getCompanySettings });
  const currency = settings?.defaultCurrency ?? "";
  const formatCurrency = (amount: number) => `${currency} ${amount.toFixed(2)}`.trim();
  const customers = useCount("customers", () => listCustomers(0, 1));
  const products = useCount("products", () => listProducts(0, 1));
  const inventory = useCount("inventory", () => listInventory(0, 1));
  const { data: warehouses } = useQuery({ queryKey: ["warehouses"], queryFn: listWarehouses });

  const { data: salesSummary } = useQuery({
    queryKey: ["reports", "sales-summary", "today"],
    queryFn: () => getSalesSummary(today(), today()),
  });
  const { data: receivables } = useQuery({
    queryKey: ["reports", "receivables-aging"],
    queryFn: getReceivablesAging,
  });
  const { data: topProducts } = useQuery({
    queryKey: ["reports", "top-products", "last-30-days"],
    queryFn: () => getTopProducts(daysAgo(30), today(), 5),
  });
  const { data: lowStock } = useQuery({
    queryKey: ["reports", "low-stock"],
    queryFn: () => getLowStockProducts(10),
  });

  const masterDataCards = [
    { label: "Customers", value: customers.data?.page.totalElements },
    { label: "Products", value: products.data?.page.totalElements },
    { label: "Warehouses", value: warehouses?.length },
    { label: "Inventory records", value: inventory.data?.page.totalElements },
  ];

  const kpiCards = [
    { label: "Today's sales", value: salesSummary ? formatCurrency(Number(salesSummary.totalSales)) : "—" },
    { label: "Sales today (count)", value: salesSummary?.saleCount ?? "—" },
    {
      label: "Outstanding receivables",
      value: receivables ? formatCurrency(Number(receivables.totalOutstanding)) : "—",
    },
    { label: "Low stock products", value: lowStock?.length ?? "—" },
  ];

  return (
    <>
      <Typography variant="h4" gutterBottom>
        Welcome, {user?.fullName}
      </Typography>
      <Typography variant="body2" color="text.secondary" sx={{ mb: 3 }}>
        Signed in as {user?.roles.join(", ")}.
      </Typography>

      <Typography variant="overline" color="text.secondary">
        Today's KPIs
      </Typography>
      <Grid container spacing={2} sx={{ mb: 3 }}>
        {kpiCards.map((card) => (
          <Grid item xs={12} sm={6} md={3} key={card.label}>
            <Card>
              <CardContent>
                <Typography variant="overline" color="text.secondary">
                  {card.label}
                </Typography>
                <Typography variant="h4">{card.value}</Typography>
              </CardContent>
            </Card>
          </Grid>
        ))}
      </Grid>

      <Typography variant="overline" color="text.secondary">
        Master data
      </Typography>
      <Grid container spacing={2} sx={{ mb: 3 }}>
        {masterDataCards.map((card) => (
          <Grid item xs={12} sm={6} md={3} key={card.label}>
            <Card>
              <CardContent>
                <Typography variant="overline" color="text.secondary">
                  {card.label}
                </Typography>
                <Typography variant="h4">{card.value ?? "—"}</Typography>
              </CardContent>
            </Card>
          </Grid>
        ))}
      </Grid>

      <Grid container spacing={2}>
        <Grid item xs={12} md={6}>
          <Card>
            <CardContent>
              <Typography variant="overline" color="text.secondary">
                Top products (last 30 days)
              </Typography>
              <List dense>
                {(topProducts ?? []).map((p) => (
                  <ListItem key={p.productId} disableGutters>
                    <ListItemText
                      primary={p.productName}
                      secondary={`${Number(p.quantitySold).toFixed(0)} sold - ${formatCurrency(Number(p.revenue))}`}
                    />
                  </ListItem>
                ))}
                {topProducts && topProducts.length === 0 && (
                  <Typography variant="body2" color="text.secondary">
                    No sales in the last 30 days.
                  </Typography>
                )}
              </List>
            </CardContent>
          </Card>
        </Grid>
        <Grid item xs={12} md={6}>
          <Card>
            <CardContent>
              <Typography variant="overline" color="text.secondary">
                Low stock alerts
              </Typography>
              <List dense>
                {(lowStock ?? []).map((p) => (
                  <ListItem key={`${p.productId}-${p.warehouseId}`} disableGutters>
                    <ListItemText
                      primary={p.productName}
                      secondary={`${p.warehouseName}: ${Number(p.quantityOnHand).toFixed(0)} on hand (min ${Number(p.minStockLevel).toFixed(0)})`}
                    />
                  </ListItem>
                ))}
                {lowStock && lowStock.length === 0 && (
                  <Typography variant="body2" color="text.secondary">
                    Nothing is below its minimum stock level.
                  </Typography>
                )}
              </List>
            </CardContent>
          </Card>
        </Grid>
      </Grid>
    </>
  );
}
