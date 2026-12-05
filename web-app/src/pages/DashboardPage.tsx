import { useQuery } from "@tanstack/react-query";
import { Box, Card, CardContent, Grid, List, ListItem, ListItemText, Typography } from "@mui/material";
import { alpha, useTheme } from "@mui/material/styles";
import type { ReactNode } from "react";
import {
  CartesianGrid,
  Line,
  LineChart,
  PolarAngleAxis,
  RadialBar,
  RadialBarChart,
  ResponsiveContainer,
  Tooltip as RechartsTooltip,
  XAxis,
  YAxis,
} from "recharts";
import PaidIcon from "@mui/icons-material/Paid";
import ReceiptLongIcon from "@mui/icons-material/ReceiptLong";
import AccountBalanceWalletIcon from "@mui/icons-material/AccountBalanceWallet";
import WarningAmberIcon from "@mui/icons-material/WarningAmber";
import PeopleIcon from "@mui/icons-material/People";
import Inventory2Icon from "@mui/icons-material/Inventory2";
import WarehouseIcon from "@mui/icons-material/Warehouse";
import StorageIcon from "@mui/icons-material/Storage";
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
  getSalesTrend,
  getTopProducts,
  today,
} from "../api/reports";

function useCount(key: string, fetcher: () => Promise<{ page: { totalElements: number } }>) {
  return useQuery({ queryKey: [key, "count"], queryFn: fetcher });
}

interface KpiCardProps {
  label: string;
  value: ReactNode;
  icon: ReactNode;
  accent: string;
}

function KpiCard({ label, value, icon, accent }: KpiCardProps) {
  return (
    <Card sx={{ height: "100%" }}>
      <CardContent>
        <Box sx={{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", mb: 1.5 }}>
          <Typography variant="overline" color="text.secondary">
            {label}
          </Typography>
          <Box
            sx={{
              width: 36,
              height: 36,
              borderRadius: 2,
              display: "flex",
              alignItems: "center",
              justifyContent: "center",
              backgroundColor: `${accent}22`,
              color: accent,
            }}
          >
            {icon}
          </Box>
        </Box>
        <Typography variant="h4" sx={{ fontWeight: 700 }}>
          {value}
        </Typography>
      </CardContent>
    </Card>
  );
}

export function DashboardPage() {
  const { user } = useAuth();
  const theme = useTheme();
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
  const { data: salesTrend } = useQuery({
    queryKey: ["reports", "sales-trend", "last-14-days"],
    queryFn: () => getSalesTrend(14),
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
    { label: "Customers", value: customers.data?.page.totalElements, icon: <PeopleIcon />, accent: "#22D3EE" },
    { label: "Products", value: products.data?.page.totalElements, icon: <Inventory2Icon />, accent: "#8B5CF6" },
    { label: "Warehouses", value: warehouses?.length, icon: <WarehouseIcon />, accent: "#34D399" },
    { label: "Inventory records", value: inventory.data?.page.totalElements, icon: <StorageIcon />, accent: "#FBBF24" },
  ];

  const kpiCards = [
    {
      label: "Today's sales",
      value: salesSummary ? formatCurrency(Number(salesSummary.totalSales)) : "—",
      icon: <PaidIcon />,
      accent: "#8B5CF6",
    },
    {
      label: "Sales today (count)",
      value: salesSummary?.saleCount ?? "—",
      icon: <ReceiptLongIcon />,
      accent: "#22D3EE",
    },
    {
      label: "Outstanding receivables",
      value: receivables ? formatCurrency(Number(receivables.totalOutstanding)) : "—",
      icon: <AccountBalanceWalletIcon />,
      accent: "#FBBF24",
    },
    {
      label: "Low stock products",
      value: lowStock?.length ?? "—",
      icon: <WarningAmberIcon />,
      accent: "#F87171",
    },
  ];

  const trendData = (salesTrend ?? []).map((p) => ({ date: p.date.slice(5), total: Number(p.total) }));

  const totalOutstanding = receivables ? Number(receivables.totalOutstanding) : 0;
  const current = receivables ? Number(receivables.current) : 0;
  const healthyPercent = totalOutstanding > 0 ? Math.round((current / totalOutstanding) * 100) : 100;

  return (
    <>
      <Typography variant="h4" gutterBottom sx={{ fontWeight: 700 }}>
        Welcome, {user?.fullName}
      </Typography>
      <Typography variant="body2" color="text.secondary" sx={{ mb: 3 }}>
        Signed in as {user?.roles.join(", ")}.
      </Typography>

      <Typography variant="overline" color="text.secondary">
        Today's KPIs
      </Typography>
      <Grid container spacing={2} sx={{ mb: 3, mt: 0.5 }}>
        {kpiCards.map((card) => (
          <Grid item xs={12} sm={6} md={3} key={card.label}>
            <KpiCard {...card} />
          </Grid>
        ))}
      </Grid>

      <Grid container spacing={2} sx={{ mb: 3 }}>
        <Grid item xs={12} md={8}>
          <Card sx={{ height: "100%" }}>
            <CardContent>
              <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>
                Sales Trend
              </Typography>
              <Typography variant="caption" color="text.secondary">
                Daily sales total — last 14 days
              </Typography>
              <Box sx={{ mt: 2 }}>
                <ResponsiveContainer width="100%" height={240}>
                  <LineChart data={trendData}>
                    <CartesianGrid strokeDasharray="3 3" stroke={alpha(theme.palette.primary.main, 0.12)} />
                    <XAxis dataKey="date" tick={{ fontSize: 11, fill: theme.palette.text.secondary }} />
                    <YAxis tick={{ fontSize: 11, fill: theme.palette.text.secondary }} />
                    <RechartsTooltip
                      contentStyle={{
                        backgroundColor: theme.palette.background.paper,
                        border: `1px solid ${alpha(theme.palette.primary.main, 0.3)}`,
                        borderRadius: 8,
                      }}
                      labelStyle={{ color: theme.palette.text.primary }}
                      itemStyle={{ color: theme.palette.text.primary }}
                      formatter={(value) => formatCurrency(Number(value))}
                    />
                    <Line type="monotone" dataKey="total" stroke={theme.palette.primary.main} strokeWidth={2.5} dot={false} />
                  </LineChart>
                </ResponsiveContainer>
              </Box>
            </CardContent>
          </Card>
        </Grid>
        <Grid item xs={12} md={4}>
          <Card sx={{ height: "100%" }}>
            <CardContent sx={{ display: "flex", flexDirection: "column", alignItems: "center" }}>
              <Typography variant="subtitle1" sx={{ fontWeight: 600, alignSelf: "flex-start" }}>
                Receivables Health
              </Typography>
              <Typography variant="caption" color="text.secondary" sx={{ alignSelf: "flex-start", mb: 1 }}>
                Share of outstanding balance that is current
              </Typography>
              <Box sx={{ position: "relative", width: "100%", height: 200 }}>
                <ResponsiveContainer width="100%" height="100%">
                  <RadialBarChart
                    innerRadius="75%"
                    outerRadius="100%"
                    data={[{ value: healthyPercent, fill: theme.palette.primary.main }]}
                    startAngle={90}
                    endAngle={-270}
                  >
                    <PolarAngleAxis type="number" domain={[0, 100]} tick={false} />
                    <RadialBar background dataKey="value" cornerRadius={10} />
                  </RadialBarChart>
                </ResponsiveContainer>
                <Box
                  sx={{
                    position: "absolute",
                    inset: 0,
                    display: "flex",
                    flexDirection: "column",
                    alignItems: "center",
                    justifyContent: "center",
                  }}
                >
                  <Typography variant="h4" sx={{ fontWeight: 700 }}>
                    {healthyPercent}
                  </Typography>
                  <Typography variant="caption" color="text.secondary">
                    / 100
                  </Typography>
                </Box>
              </Box>
            </CardContent>
          </Card>
        </Grid>
      </Grid>

      <Typography variant="overline" color="text.secondary">
        Master data
      </Typography>
      <Grid container spacing={2} sx={{ mb: 3, mt: 0.5 }}>
        {masterDataCards.map((card) => (
          <Grid item xs={12} sm={6} md={3} key={card.label}>
            <KpiCard label={card.label} value={card.value ?? "—"} icon={card.icon} accent={card.accent} />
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
