import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Link as RouterLink } from "react-router-dom";
import DownloadIcon from "@mui/icons-material/Download";
import ListAltIcon from "@mui/icons-material/ListAlt";
import {
  Box,
  Button,
  Card,
  CardContent,
  Grid,
  IconButton,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableRow,
  TextField,
  Tooltip,
  Typography,
} from "@mui/material";
import {
  daysAgo,
  getLowStockProducts,
  getPaymentCollectionSummary,
  getReceivablesAging,
  getSalesSummary,
  getSalesTrend,
  getSalesmanLeaderboard,
  getTopCustomers,
  getTopProducts,
  today,
} from "../api/reports";
import { downloadCsv } from "../utils/csv";

function ReportCard({
  title,
  onExport,
  children,
}: {
  title: string;
  onExport?: () => void;
  children: React.ReactNode;
}) {
  return (
    <Card>
      <CardContent>
        <Stack direction="row" justifyContent="space-between" alignItems="center" sx={{ mb: 1 }}>
          <Typography variant="overline" color="text.secondary">
            {title}
          </Typography>
          {onExport && (
            <Tooltip title="Export CSV">
              <IconButton size="small" onClick={onExport}>
                <DownloadIcon fontSize="small" />
              </IconButton>
            </Tooltip>
          )}
        </Stack>
        {children}
      </CardContent>
    </Card>
  );
}

function KpiRow({ items }: { items: { label: string; value: string | number }[] }) {
  return (
    <Grid container spacing={2}>
      {items.map((item) => (
        <Grid item xs={6} sm={3} key={item.label}>
          <Typography variant="caption" color="text.secondary">
            {item.label}
          </Typography>
          <Typography variant="h6">{item.value}</Typography>
        </Grid>
      ))}
    </Grid>
  );
}

export function ReportsPage() {
  const [from, setFrom] = useState(daysAgo(30));
  const [to, setTo] = useState(today());

  const salesSummary = useQuery({
    queryKey: ["reports", "sales-summary", from, to],
    queryFn: () => getSalesSummary(from, to),
  });
  const salesTrend = useQuery({
    queryKey: ["reports", "sales-trend"],
    queryFn: () => getSalesTrend(30),
  });
  const topProducts = useQuery({
    queryKey: ["reports", "top-products", from, to],
    queryFn: () => getTopProducts(from, to, 10),
  });
  const topCustomers = useQuery({
    queryKey: ["reports", "top-customers", from, to],
    queryFn: () => getTopCustomers(from, to, 10),
  });
  const receivablesAging = useQuery({
    queryKey: ["reports", "receivables-aging"],
    queryFn: getReceivablesAging,
  });
  const lowStock = useQuery({
    queryKey: ["reports", "low-stock"],
    queryFn: () => getLowStockProducts(20),
  });
  const paymentCollection = useQuery({
    queryKey: ["reports", "payment-collection", from, to],
    queryFn: () => getPaymentCollectionSummary(from, to),
  });
  const leaderboard = useQuery({
    queryKey: ["reports", "salesman-leaderboard", from, to],
    queryFn: () => getSalesmanLeaderboard(from, to, 10),
  });

  return (
    <Box>
      <Stack direction="row" justifyContent="space-between" alignItems="center" sx={{ mb: 2 }}>
        <Typography variant="h5">Reports</Typography>
        <Button component={RouterLink} to="/reports/invoice-report" variant="outlined" startIcon={<ListAltIcon />}>
          Invoice Report
        </Button>
      </Stack>
      <Stack direction="row" spacing={2} sx={{ mb: 3 }}>
        <TextField
          label="From"
          type="date"
          size="small"
          value={from}
          onChange={(e) => setFrom(e.target.value)}
          InputLabelProps={{ shrink: true }}
        />
        <TextField
          label="To"
          type="date"
          size="small"
          value={to}
          onChange={(e) => setTo(e.target.value)}
          InputLabelProps={{ shrink: true }}
        />
      </Stack>

      <Grid container spacing={2}>
        <Grid item xs={12}>
          <ReportCard title={`Sales Summary (${from} to ${to})`}>
            <KpiRow
              items={[
                { label: "Total Sales", value: salesSummary.data?.totalSales ?? "—" },
                { label: "Sale Count", value: salesSummary.data?.saleCount ?? "—" },
                { label: "Total Tax", value: salesSummary.data?.totalTax ?? "—" },
                { label: "Total Discount", value: salesSummary.data?.totalDiscount ?? "—" },
              ]}
            />
          </ReportCard>
        </Grid>

        <Grid item xs={12} md={6}>
          <ReportCard
            title="Daily Sales Trend (last 30 days)"
            onExport={() =>
              downloadCsv("sales-trend.csv", ["date", "total"], salesTrend.data ?? [])
            }
          >
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Date</TableCell>
                  <TableCell align="right">Total</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {(salesTrend.data ?? []).map((point) => (
                  <TableRow key={point.date}>
                    <TableCell>{point.date}</TableCell>
                    <TableCell align="right">{point.total}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </ReportCard>
        </Grid>

        <Grid item xs={12} md={6}>
          <ReportCard
            title="Top Products"
            onExport={() =>
              downloadCsv(
                "top-products.csv",
                ["productName", "quantitySold", "revenue"],
                topProducts.data ?? [],
              )
            }
          >
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Product</TableCell>
                  <TableCell align="right">Qty Sold</TableCell>
                  <TableCell align="right">Revenue</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {(topProducts.data ?? []).map((p) => (
                  <TableRow key={p.productId}>
                    <TableCell>{p.productName}</TableCell>
                    <TableCell align="right">{p.quantitySold}</TableCell>
                    <TableCell align="right">{p.revenue}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </ReportCard>
        </Grid>

        <Grid item xs={12} md={6}>
          <ReportCard
            title="Top Customers"
            onExport={() =>
              downloadCsv("top-customers.csv", ["customerName", "totalPurchased"], topCustomers.data ?? [])
            }
          >
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Customer</TableCell>
                  <TableCell align="right">Total Purchased</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {(topCustomers.data ?? []).map((c) => (
                  <TableRow key={c.customerId}>
                    <TableCell>{c.customerName}</TableCell>
                    <TableCell align="right">{c.totalPurchased}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </ReportCard>
        </Grid>

        <Grid item xs={12} md={6}>
          <ReportCard
            title="Salesman Leaderboard"
            onExport={() =>
              downloadCsv(
                "salesman-leaderboard.csv",
                ["salesmanName", "totalSales", "saleCount"],
                leaderboard.data ?? [],
              )
            }
          >
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Salesman</TableCell>
                  <TableCell align="right">Total Sales</TableCell>
                  <TableCell align="right">Sale Count</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {(leaderboard.data ?? []).map((l) => (
                  <TableRow key={l.salesmanId}>
                    <TableCell>{l.salesmanName}</TableCell>
                    <TableCell align="right">{l.totalSales}</TableCell>
                    <TableCell align="right">{l.saleCount}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </ReportCard>
        </Grid>

        <Grid item xs={12} md={6}>
          <ReportCard title="Receivables Aging">
            <KpiRow
              items={[
                { label: "Total Outstanding", value: receivablesAging.data?.totalOutstanding ?? "—" },
                { label: "Current", value: receivablesAging.data?.current ?? "—" },
                { label: "1-30 Days", value: receivablesAging.data?.overdue1To30Days ?? "—" },
                { label: "31-60 Days", value: receivablesAging.data?.overdue31To60Days ?? "—" },
              ]}
            />
            <Box sx={{ mt: 1 }}>
              <Typography variant="caption" color="text.secondary">
                61+ Days
              </Typography>
              <Typography variant="h6">{receivablesAging.data?.overdue61PlusDays ?? "—"}</Typography>
            </Box>
          </ReportCard>
        </Grid>

        <Grid item xs={12} md={6}>
          <ReportCard title={`Payment Collection (${from} to ${to})`}>
            <KpiRow
              items={[
                { label: "Total Collected", value: paymentCollection.data?.totalCollected ?? "—" },
                { label: "Payment Count", value: paymentCollection.data?.paymentCount ?? "—" },
              ]}
            />
          </ReportCard>
        </Grid>

        <Grid item xs={12}>
          <ReportCard
            title="Low Stock Products"
            onExport={() =>
              downloadCsv(
                "low-stock.csv",
                ["productName", "warehouseName", "quantityOnHand", "minStockLevel"],
                lowStock.data ?? [],
              )
            }
          >
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Product</TableCell>
                  <TableCell>Warehouse</TableCell>
                  <TableCell align="right">On Hand</TableCell>
                  <TableCell align="right">Min Level</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {(lowStock.data ?? []).map((p) => (
                  <TableRow key={`${p.productId}-${p.warehouseId}`}>
                    <TableCell>{p.productName}</TableCell>
                    <TableCell>{p.warehouseName}</TableCell>
                    <TableCell align="right">{p.quantityOnHand}</TableCell>
                    <TableCell align="right">{p.minStockLevel}</TableCell>
                  </TableRow>
                ))}
                {lowStock.data && lowStock.data.length === 0 && (
                  <TableRow>
                    <TableCell colSpan={4}>
                      <Typography variant="body2" color="text.secondary">
                        Nothing is below its minimum stock level.
                      </Typography>
                    </TableCell>
                  </TableRow>
                )}
              </TableBody>
            </Table>
          </ReportCard>
        </Grid>
      </Grid>
    </Box>
  );
}
