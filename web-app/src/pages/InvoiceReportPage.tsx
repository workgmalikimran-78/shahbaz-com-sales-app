import { Fragment, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Link as RouterLink } from "react-router-dom";
import DownloadIcon from "@mui/icons-material/Download";
import PrintIcon from "@mui/icons-material/Print";
import ArrowBackIcon from "@mui/icons-material/ArrowBack";
import {
  Autocomplete,
  Box,
  Button,
  Card,
  Link,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  TextField,
  Typography,
  type SxProps,
  type Theme,
} from "@mui/material";
import { daysAgo, getInvoiceReport, today, type InvoiceReportEntry } from "../api/reports";
import { listCustomers } from "../api/customers";
import { listUsers } from "../api/users";
import { useDebouncedValue } from "../hooks/useDebouncedValue";
import { downloadCsv } from "../utils/csv";
import { formatAmount, formatDotDate, formatRate, formatSlashDate } from "../utils/format";
import type { Customer, UserSummary } from "../api/types";

/** Column widths (%) in legacy SNO|CODE|BILL NO|Name|Item|QTY|Rate|TOTAL|CASH|CHQ|CHQ#|DATE|BANK|DISC|VOUCHER NO|REMARKS order - sums to 100 so `table-layout: fixed` keeps every column on one printed page instead of letting the browser clip columns past the page edge. */
const COLUMN_WIDTHS = [3, 6, 7, 8, 12, 4, 6, 7, 6, 6, 6, 6, 6, 5, 6, 6];
const COLUMN_COUNT = COLUMN_WIDTHS.length;

/** This report reproduces a printed paper form - every cell boxed in a black grid on white, like
 * the legacy spreadsheet it replaces - so colors are hardcoded rather than theme tokens and stay
 * the same in light or dark mode (same reasoning as printing an invoice PDF: the document has its
 * own fixed "paper" look independent of the app chrome around it). */
const PAPER_TEXT = "#000";
const PAPER_MUTED_TEXT = "rgba(0, 0, 0, 0.6)";
const GRID_BORDER = "1px solid rgba(0, 0, 0, 0.6)";
const CELL_SX: SxProps<Theme> = {
  border: GRID_BORDER,
  fontSize: 11,
  color: PAPER_TEXT,
  whiteSpace: "normal",
  wordBreak: "break-word",
};
const HEADER_CELL_SX: SxProps<Theme> = { ...CELL_SX, fontWeight: 700, backgroundColor: "rgba(0, 0, 0, 0.04)" };
const TOTAL_ROW_SX: SxProps<Theme> = { "& td": { fontWeight: 700 } };

const COLUMN_LABELS = [
  "#",
  "Code",
  "Invoice #",
  "Customer",
  "Item",
  "Qty",
  "Rate",
  "Total",
  "Cash",
  "Chq",
  "Chq #",
  "Date",
  "Bank",
  "Disc",
  "Voucher #",
  "Remarks",
];
const RIGHT_ALIGNED_COLUMNS = new Set(["Qty", "Rate", "Total", "Cash", "Chq", "Disc"]);

interface InvoiceReportCsvRow {
  customerCode: string;
  invoiceNumber: string;
  date: string;
  customerName: string;
  sku: string;
  productName: string;
  quantity: string;
  unitPrice: string;
  lineTotal: string;
  cashTotal: string;
  chequeTotal: string;
  chequeNumbers: string;
  bankNames: string;
  discountTotal: string;
  voucherNumbers: string;
  remarks: string;
}

function toCsvRows(entries: InvoiceReportEntry[]): InvoiceReportCsvRow[] {
  return entries.flatMap((entry) =>
    entry.items.map((item) => ({
      customerCode: entry.customerCode ?? "",
      invoiceNumber: entry.invoiceNumber ?? "",
      date: entry.postedAt.slice(0, 10),
      customerName: entry.customerName,
      sku: item.sku ?? "",
      productName: item.productName,
      quantity: item.quantity,
      unitPrice: item.unitPrice,
      lineTotal: item.lineTotal,
      cashTotal: entry.cashTotal,
      chequeTotal: entry.chequeTotal,
      chequeNumbers: entry.chequeNumbers ?? "",
      bankNames: entry.bankNames ?? "",
      discountTotal: entry.discountTotal,
      voucherNumbers: entry.paymentNumbers ?? "",
      remarks: entry.remarks ?? "",
    })),
  );
}

/** "All invoices share this salesman/vehicle" vs "spans several" - mirrors the legacy report's
 * single SALESMAN/VECHILE header fields, which only make sense for a single-route report. */
function summarizeDistinctValue(values: (string | null | undefined)[], selected?: string): string {
  if (selected) return selected;
  const distinct = Array.from(new Set(values.filter((v): v is string => Boolean(v))));
  if (distinct.length === 0) return "—";
  if (distinct.length === 1) return distinct[0];
  return "Multiple";
}

export function InvoiceReportPage() {
  const [from, setFrom] = useState(daysAgo(30));
  const [to, setTo] = useState(today());
  const [customer, setCustomer] = useState<Customer | null>(null);
  const [customerSearch, setCustomerSearch] = useState("");
  const debouncedCustomerSearch = useDebouncedValue(customerSearch);
  const [salesman, setSalesman] = useState<UserSummary | null>(null);

  const customerOptionsQuery = useQuery({
    queryKey: ["customers", "options", debouncedCustomerSearch],
    queryFn: () => listCustomers(0, 10, debouncedCustomerSearch || undefined),
    enabled: debouncedCustomerSearch.length > 0,
  });

  const salesmenQuery = useQuery({
    queryKey: ["users", "salesmen"],
    queryFn: () => listUsers(0, 100),
  });
  const salesmenOptions = (salesmenQuery.data?.content ?? []).filter((u) => u.roles.includes("SALESMAN"));

  const { data, isLoading } = useQuery({
    queryKey: ["reports", "invoice-report", from, to, customer?.id, salesman?.id],
    queryFn: () => getInvoiceReport(from, to, customer?.id, salesman?.id),
  });

  const entries = data?.entries ?? [];
  const salesmanLabel = summarizeDistinctValue(
    entries.map((e) => e.salesmanName),
    salesman?.fullName,
  );
  const vehicleLabel = summarizeDistinctValue(entries.map((e) => e.vehicleNo));

  return (
    <Box>
      <Stack direction="row" spacing={1} alignItems="center" sx={{ mb: 2 }} className="no-print">
        <Link component={RouterLink} to="/reports" sx={{ display: "flex", alignItems: "center" }}>
          <ArrowBackIcon fontSize="small" />
        </Link>
        <Typography variant="h5">Invoice Report</Typography>
      </Stack>

      <Stack direction="row" spacing={2} alignItems="center" sx={{ mb: 3 }} className="no-print" flexWrap="wrap" useFlexGap>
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
        <Autocomplete
          size="small"
          sx={{ width: 240 }}
          options={customerOptionsQuery.data?.content ?? []}
          getOptionLabel={(option) => option.name}
          value={customer}
          onChange={(_, value) => setCustomer(value)}
          inputValue={customerSearch}
          onInputChange={(_, value) => setCustomerSearch(value)}
          renderInput={(params) => <TextField {...params} label="Customer (optional)" />}
          isOptionEqualToValue={(option, value) => option.id === value.id}
        />
        <Autocomplete
          size="small"
          sx={{ width: 220 }}
          options={salesmenOptions}
          getOptionLabel={(option) => option.fullName}
          value={salesman}
          onChange={(_, value) => setSalesman(value)}
          renderInput={(params) => <TextField {...params} label="Salesman (optional)" />}
          isOptionEqualToValue={(option, value) => option.id === value.id}
        />
        {(customer || salesman) && (
          <Typography
            component="button"
            onClick={() => {
              setCustomer(null);
              setCustomerSearch("");
              setSalesman(null);
            }}
            sx={{ color: "primary.main", background: "none", border: "none", cursor: "pointer", fontSize: "0.875rem" }}
          >
            Clear filters
          </Typography>
        )}
        <Box sx={{ flexGrow: 1 }} />
        <Button
          size="small"
          startIcon={<DownloadIcon />}
          disabled={entries.length === 0}
          onClick={() =>
            downloadCsv(
              `invoice-report-${from}-to-${to}.csv`,
              [
                "customerCode",
                "invoiceNumber",
                "date",
                "customerName",
                "sku",
                "productName",
                "quantity",
                "unitPrice",
                "lineTotal",
                "cashTotal",
                "chequeTotal",
                "chequeNumbers",
                "bankNames",
                "discountTotal",
                "voucherNumbers",
                "remarks",
              ],
              toCsvRows(entries),
            )
          }
        >
          Export CSV
        </Button>
        <Button size="small" startIcon={<PrintIcon />} onClick={() => window.print()}>
          Print
        </Button>
      </Stack>

      <Card sx={{ p: 2, bgcolor: "#fff", color: PAPER_TEXT }} className="invoice-report-print-area">
        <Stack direction="row" justifyContent="space-between" alignItems="flex-start" sx={{ mb: 2 }} flexWrap="wrap">
          <Table size="small" sx={{ width: "auto", border: GRID_BORDER }}>
            <TableBody>
              <TableRow>
                <TableCell sx={{ ...CELL_SX, fontWeight: 700 }}>Date</TableCell>
                <TableCell sx={CELL_SX}>
                  {formatSlashDate(from)} to {formatSlashDate(to)}
                </TableCell>
              </TableRow>
              <TableRow>
                <TableCell sx={{ ...CELL_SX, fontWeight: 700 }}>Salesman</TableCell>
                <TableCell sx={CELL_SX}>{salesmanLabel}</TableCell>
              </TableRow>
              <TableRow>
                <TableCell sx={{ ...CELL_SX, fontWeight: 700 }}>Vehicle</TableCell>
                <TableCell sx={CELL_SX}>{vehicleLabel}</TableCell>
              </TableRow>
            </TableBody>
          </Table>
          <Typography variant="h6" sx={{ fontWeight: 700, textAlign: "center", flexGrow: 1, color: PAPER_TEXT }}>
            INVOICE REPORT
          </Typography>
          <Box sx={{ width: 160 }} />
        </Stack>
        {customer && (
          <Typography variant="caption" sx={{ display: "block", mb: 1, color: PAPER_MUTED_TEXT }}>
            Customer: {customer.name}
          </Typography>
        )}

        <TableContainer sx={{ mt: 1, overflowX: "auto" }}>
          <Table size="small" sx={{ tableLayout: "fixed", width: "100%", borderCollapse: "collapse" }}>
            <TableHead>
              <TableRow>
                {COLUMN_LABELS.map((label, i) => (
                  <TableCell
                    key={label}
                    align={RIGHT_ALIGNED_COLUMNS.has(label) ? "right" : "left"}
                    sx={{ ...HEADER_CELL_SX, width: `${COLUMN_WIDTHS[i]}%` }}
                  >
                    {label}
                  </TableCell>
                ))}
              </TableRow>
            </TableHead>
            <TableBody>
              {entries.map((entry, index) => (
                <InvoiceGroup key={entry.saleId} index={index + 1} entry={entry} />
              ))}
              {!isLoading && entries.length === 0 && (
                <TableRow>
                  <TableCell colSpan={COLUMN_COUNT} sx={CELL_SX}>
                    <Typography variant="body2" sx={{ py: 2, textAlign: "center", color: PAPER_MUTED_TEXT }}>
                      No posted invoices in this range.
                    </Typography>
                  </TableCell>
                </TableRow>
              )}
            </TableBody>
          </Table>
        </TableContainer>

        <Box sx={{ mt: 4 }}>
          <Typography variant="overline" sx={{ color: PAPER_MUTED_TEXT }}>
            Product Summary
          </Typography>
          <TableContainer sx={{ mt: 1, maxWidth: 480 }}>
            <Table size="small" sx={{ borderCollapse: "collapse" }}>
              <TableHead>
                <TableRow>
                  <TableCell sx={HEADER_CELL_SX}>Product</TableCell>
                  <TableCell align="right" sx={HEADER_CELL_SX}>
                    Qty
                  </TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {(data?.categorySummary ?? []).map((category) => (
                  <Fragment key={category.categoryName}>
                    <TableRow>
                      <TableCell sx={{ ...CELL_SX, fontWeight: 700 }}>{category.categoryName}</TableCell>
                      <TableCell align="right" sx={{ ...CELL_SX, fontWeight: 700 }}>
                        {formatAmount(category.quantityTotal)}
                      </TableCell>
                    </TableRow>
                    {category.products.map((p) => (
                      <TableRow key={`${category.categoryName}-${p.productName}`}>
                        <TableCell sx={{ ...CELL_SX, pl: 3 }}>{p.productName}</TableCell>
                        <TableCell align="right" sx={CELL_SX}>
                          {formatAmount(p.quantityTotal)}
                        </TableCell>
                      </TableRow>
                    ))}
                  </Fragment>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
        </Box>

        <Box sx={{ mt: 4 }}>
          <Typography variant="overline" sx={{ color: PAPER_MUTED_TEXT }}>
            Grand Totals
          </Typography>
          <Table size="small" sx={{ mt: 1, width: "auto", borderCollapse: "collapse" }}>
            <TableHead>
              <TableRow>
                <TableCell sx={HEADER_CELL_SX}>Amount Total</TableCell>
                <TableCell sx={HEADER_CELL_SX}>Cash Total</TableCell>
                <TableCell sx={HEADER_CELL_SX}>Cheque Total</TableCell>
                <TableCell sx={HEADER_CELL_SX}>Discount Total</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              <TableRow>
                <TableCell sx={{ ...CELL_SX, fontWeight: 700 }}>{formatAmount(data?.grandAmountTotal)}</TableCell>
                <TableCell sx={{ ...CELL_SX, fontWeight: 700 }}>{formatAmount(data?.grandCashTotal)}</TableCell>
                <TableCell sx={{ ...CELL_SX, fontWeight: 700 }}>{formatAmount(data?.grandChequeTotal)}</TableCell>
                <TableCell sx={{ ...CELL_SX, fontWeight: 700 }}>{formatAmount(data?.grandDiscountTotal)}</TableCell>
              </TableRow>
            </TableBody>
          </Table>
        </Box>

        <Stack direction="row" justifyContent="space-between" sx={{ mt: 8, pt: 2 }}>
          <Box sx={{ width: "40%", borderTop: GRID_BORDER, textAlign: "center", pt: 0.5 }}>
            <Typography variant="caption" sx={{ color: PAPER_MUTED_TEXT }}>
              Salesman Signature
            </Typography>
          </Box>
          <Box sx={{ width: "40%", borderTop: GRID_BORDER, textAlign: "center", pt: 0.5 }}>
            <Typography variant="caption" sx={{ color: PAPER_MUTED_TEXT }}>
              Manager Signature
            </Typography>
          </Box>
        </Stack>
      </Card>
    </Box>
  );
}

/**
 * Mirrors the legacy spreadsheet's actual layout: SNO/Code/Invoice#/Customer and the payment
 * columns (Cash/Chq/Chq#/Date/Bank/Disc/Voucher#/Remarks) are a single merged cell spanning every
 * item row of the invoice - one value per invoice, shown once - while Item/Qty/Rate/Total are
 * per-line. The "Total :-" row below is its own separate set of cells: it repeats the Cash/Chq
 * figures (an invoice is usually settled by one payment, so these match the merged cell above) and
 * dashes out the columns that don't get re-summed, exactly like the paper form.
 */
function InvoiceGroup({ index, entry }: { index: number; entry: InvoiceReportEntry }) {
  const rowSpan = entry.items.length;
  return (
    <>
      {entry.items.map((item, itemIndex) => (
        <TableRow key={`${entry.saleId}-${itemIndex}`}>
          {itemIndex === 0 && (
            <>
              <TableCell rowSpan={rowSpan} sx={CELL_SX}>
                {index}
              </TableCell>
              <TableCell rowSpan={rowSpan} sx={CELL_SX}>
                {entry.customerCode ?? "-"}
              </TableCell>
              <TableCell rowSpan={rowSpan} sx={CELL_SX}>
                {entry.invoiceNumber ?? "-"}
              </TableCell>
              <TableCell rowSpan={rowSpan} sx={CELL_SX}>
                {entry.customerName}
              </TableCell>
            </>
          )}
          <TableCell sx={CELL_SX}>
            {item.sku ? `${item.sku} - ` : ""}
            {item.productName}
          </TableCell>
          <TableCell align="right" sx={CELL_SX}>
            {formatAmount(item.quantity)}
          </TableCell>
          <TableCell align="right" sx={CELL_SX}>
            {formatRate(item.unitPrice)}
          </TableCell>
          <TableCell align="right" sx={CELL_SX}>
            {formatAmount(item.lineTotal)}
          </TableCell>
          {itemIndex === 0 && (
            <>
              <TableCell align="right" rowSpan={rowSpan} sx={CELL_SX}>
                {formatAmount(entry.cashTotal)}
              </TableCell>
              <TableCell align="right" rowSpan={rowSpan} sx={CELL_SX}>
                {formatAmount(entry.chequeTotal)}
              </TableCell>
              <TableCell rowSpan={rowSpan} sx={CELL_SX}>
                {entry.chequeNumbers ?? "-"}
              </TableCell>
              <TableCell rowSpan={rowSpan} sx={CELL_SX}>
                {formatDotDate(entry.chequeClearingDate)}
              </TableCell>
              <TableCell rowSpan={rowSpan} sx={CELL_SX}>
                {entry.bankNames ?? "-"}
              </TableCell>
              <TableCell align="right" rowSpan={rowSpan} sx={CELL_SX}>
                {formatAmount(entry.discountTotal)}
              </TableCell>
              <TableCell rowSpan={rowSpan} sx={CELL_SX}>
                {entry.paymentNumbers ?? "-"}
              </TableCell>
              <TableCell rowSpan={rowSpan} sx={CELL_SX}>
                {entry.remarks ?? "-"}
              </TableCell>
            </>
          )}
        </TableRow>
      ))}
      <TableRow sx={TOTAL_ROW_SX}>
        <TableCell sx={CELL_SX} />
        <TableCell sx={CELL_SX} />
        <TableCell sx={CELL_SX} />
        <TableCell sx={CELL_SX} />
        <TableCell sx={CELL_SX}>Total :-</TableCell>
        <TableCell align="right" sx={CELL_SX}>
          {formatAmount(entry.quantityTotal)}
        </TableCell>
        <TableCell sx={CELL_SX} />
        <TableCell align="right" sx={CELL_SX}>
          {formatAmount(entry.grandTotal)}
        </TableCell>
        <TableCell align="right" sx={CELL_SX}>
          {formatAmount(entry.cashTotal)}
        </TableCell>
        <TableCell align="right" sx={CELL_SX}>
          {formatAmount(entry.chequeTotal)}
        </TableCell>
        <TableCell sx={CELL_SX}>-</TableCell>
        <TableCell sx={CELL_SX}>-</TableCell>
        <TableCell sx={CELL_SX}>-</TableCell>
        <TableCell sx={CELL_SX}>-</TableCell>
        <TableCell sx={CELL_SX}>-</TableCell>
        <TableCell sx={CELL_SX}>-</TableCell>
      </TableRow>
    </>
  );
}
