import { useState } from "react";
import { useSearchParams } from "react-router-dom";
import { useMutation, useQuery } from "@tanstack/react-query";
import { DataGrid, type GridColDef, type GridRowParams } from "@mui/x-data-grid";
import PrintIcon from "@mui/icons-material/Print";
import EmailIcon from "@mui/icons-material/Email";
import WhatsAppIcon from "@mui/icons-material/WhatsApp";
import {
  Alert,
  Autocomplete,
  Box,
  Card,
  Dialog,
  DialogContent,
  DialogTitle,
  IconButton,
  List,
  ListItem,
  ListItemText,
  MenuItem,
  Snackbar,
  Stack,
  TextField,
  Tooltip,
  Typography,
} from "@mui/material";
import { getPaymentPdfBlobUrl, listPayments, sendPaymentEmail, sendPaymentWhatsApp } from "../api/payments";
import { listCustomers } from "../api/customers";
import { extractErrorMessage } from "../api/client";
import { useDebouncedValue } from "../hooks/useDebouncedValue";
import type { Customer, Payment, PaymentMethod } from "../api/types";

const PAYMENT_METHODS: PaymentMethod[] = ["CASH", "BANK_TRANSFER", "CHEQUE", "MIXED", "OTHER"];
const PAYMENT_STATUSES: Payment["status"][] = ["DRAFT", "RECORDED", "ALLOCATED", "REVERSED"];

export function PaymentsPage() {
  const [searchParams] = useSearchParams();
  const initialCustomerId = searchParams.get("customerId");
  const initialCustomerName = searchParams.get("customerName");

  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState(10);
  const [selectedPayment, setSelectedPayment] = useState<Payment | null>(null);
  const [toast, setToast] = useState<{ severity: "success" | "warning" | "error"; message: string } | null>(null);

  // Seeded from the URL so the Customers list's "Payments" action can land here pre-filtered -
  // a synthetic Customer carrying just id/name, enough to display and filter by until the user
  // changes the selection themselves.
  const [customer, setCustomer] = useState<Customer | null>(
    initialCustomerId ? ({ id: initialCustomerId, name: initialCustomerName ?? initialCustomerId } as Customer) : null,
  );
  const [customerSearch, setCustomerSearch] = useState(initialCustomerName ?? "");
  const [paymentMethod, setPaymentMethod] = useState<PaymentMethod | "">("");
  const [status, setStatus] = useState<Payment["status"] | "">("");
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const [receiptSearch, setReceiptSearch] = useState("");
  const debouncedCustomerSearch = useDebouncedValue(customerSearch);
  const debouncedReceiptSearch = useDebouncedValue(receiptSearch);

  const customerOptionsQuery = useQuery({
    queryKey: ["customers", "options", debouncedCustomerSearch],
    queryFn: () => listCustomers(0, 10, debouncedCustomerSearch || undefined),
    enabled: debouncedCustomerSearch.length > 0,
  });

  const { data, isLoading } = useQuery({
    queryKey: ["payments", page, pageSize, customer?.id, paymentMethod, status, from, to, debouncedReceiptSearch],
    queryFn: () =>
      listPayments(page, pageSize, {
        customerId: customer?.id,
        paymentMethod: paymentMethod || undefined,
        status: status || undefined,
        from: from ? `${from}T00:00:00Z` : undefined,
        to: to ? `${to}T23:59:59Z` : undefined,
        paymentNumberPrefix: debouncedReceiptSearch || undefined,
      }),
  });

  const printMutation = useMutation({
    mutationFn: getPaymentPdfBlobUrl,
    onSuccess: (url) => {
      window.open(url, "_blank", "noopener,noreferrer");
      setTimeout(() => URL.revokeObjectURL(url), 60_000);
    },
    onError: (error) => setToast({ severity: "error", message: extractErrorMessage(error) }),
  });

  const emailMutation = useMutation({
    mutationFn: sendPaymentEmail,
    onSuccess: (result) => {
      const parts: string[] = [];
      if (result.customerEmailSent) {
        parts.push(`sent to customer (${result.customerEmail})`);
      } else {
        parts.push(`customer: ${result.customerEmailError ?? "not sent"}`);
      }
      if (result.adminEmailSent) {
        parts.push(`sent to admin (${result.adminEmail})`);
      } else {
        parts.push(`admin: ${result.adminEmailError ?? "not sent"}`);
      }
      const severity = result.customerEmailSent || result.adminEmailSent ? "success" : "warning";
      setToast({ severity, message: parts.join(" · ") });
    },
    onError: (error) => setToast({ severity: "error", message: extractErrorMessage(error) }),
  });

  const whatsAppMutation = useMutation({
    mutationFn: sendPaymentWhatsApp,
    onSuccess: (result) => {
      setToast({
        severity: result.whatsappSent ? "success" : "warning",
        message: result.whatsappSent ? `sent to ${result.whatsappNumber}` : result.whatsappError ?? "not sent",
      });
    },
    onError: (error) => setToast({ severity: "error", message: extractErrorMessage(error) }),
  });

  function resetPageAnd<T>(setter: (value: T) => void) {
    return (value: T) => {
      setter(value);
      setPage(0);
    };
  }

  function clearFilters() {
    setCustomer(null);
    setCustomerSearch("");
    setPaymentMethod("");
    setStatus("");
    setFrom("");
    setTo("");
    setReceiptSearch("");
    setPage(0);
  }

  const hasActiveFilters = Boolean(customer || paymentMethod || status || from || to || receiptSearch);

  const columns: GridColDef<Payment>[] = [
    {
      field: "paymentNumber",
      headerName: "Payment #",
      width: 150,
      valueGetter: (_, row) => row.paymentNumber ?? "(pending)",
    },
    { field: "customerName", headerName: "Customer", flex: 1, minWidth: 180 },
    { field: "amount", headerName: "Amount", width: 120 },
    { field: "paymentMethod", headerName: "Method", width: 140 },
    { field: "status", headerName: "Status", width: 120 },
    { field: "receivedByName", headerName: "Received By", width: 160, valueGetter: (_, row) => row.receivedByName ?? "—" },
    {
      field: "receivedAt",
      headerName: "Received At",
      width: 190,
      valueGetter: (_, row) => new Date(row.receivedAt).toLocaleString(),
    },
    { field: "allocations", headerName: "Allocations", width: 110, valueGetter: (_, row) => row.allocations.length },
    {
      field: "actions",
      headerName: "",
      width: 140,
      sortable: false,
      filterable: false,
      // stopPropagation on each click - this grid's onRowClick opens the allocations dialog,
      // which these icon buttons should not also trigger.
      renderCell: (params) => (
        <Stack direction="row" onClick={(e) => e.stopPropagation()}>
          <Tooltip title="Print receipt">
            <IconButton size="small" onClick={() => printMutation.mutate(params.row.id)}>
              <PrintIcon fontSize="small" />
            </IconButton>
          </Tooltip>
          <Tooltip title="Email receipt to customer">
            <IconButton size="small" onClick={() => emailMutation.mutate(params.row.id)}>
              <EmailIcon fontSize="small" />
            </IconButton>
          </Tooltip>
          <Tooltip title="Send receipt to customer on WhatsApp">
            <IconButton size="small" onClick={() => whatsAppMutation.mutate(params.row.id)}>
              <WhatsAppIcon fontSize="small" />
            </IconButton>
          </Tooltip>
        </Stack>
      ),
    },
  ];

  return (
    <Box>
      <Typography variant="h5" sx={{ mb: 2 }}>
        Payments
      </Typography>
      <Stack direction="row" sx={{ mb: 2 }}>
        <Typography variant="body2" color="text.secondary">
          Payments are collected by salesmen in the mobile app — this is a management view, not an entry point.
          Click a row to see which invoices it was allocated against.
        </Typography>
      </Stack>

      <Stack direction="row" spacing={2} flexWrap="wrap" useFlexGap sx={{ mb: 2 }}>
        <Autocomplete
          size="small"
          sx={{ width: 240 }}
          options={customerOptionsQuery.data?.content ?? []}
          getOptionLabel={(option) => option.name}
          value={customer}
          onChange={(_, value) => resetPageAnd(setCustomer)(value)}
          inputValue={customerSearch}
          onInputChange={(_, value) => setCustomerSearch(value)}
          renderInput={(params) => <TextField {...params} label="Customer" />}
          isOptionEqualToValue={(option, value) => option.id === value.id}
        />
        <TextField
          label="Receipt #"
          size="small"
          sx={{ width: 160 }}
          value={receiptSearch}
          onChange={(e) => resetPageAnd(setReceiptSearch)(e.target.value)}
        />
        <TextField
          label="Method"
          select
          size="small"
          sx={{ width: 160 }}
          value={paymentMethod}
          onChange={(e) => resetPageAnd(setPaymentMethod)(e.target.value as PaymentMethod | "")}
        >
          <MenuItem value="">All methods</MenuItem>
          {PAYMENT_METHODS.map((method) => (
            <MenuItem key={method} value={method}>
              {method.replace("_", " ")}
            </MenuItem>
          ))}
        </TextField>
        <TextField
          label="Status"
          select
          size="small"
          sx={{ width: 150 }}
          value={status}
          onChange={(e) => resetPageAnd(setStatus)(e.target.value as Payment["status"] | "")}
        >
          <MenuItem value="">All statuses</MenuItem>
          {PAYMENT_STATUSES.map((s) => (
            <MenuItem key={s} value={s}>
              {s}
            </MenuItem>
          ))}
        </TextField>
        <TextField
          label="From"
          type="date"
          size="small"
          sx={{ width: 160 }}
          InputLabelProps={{ shrink: true }}
          value={from}
          onChange={(e) => resetPageAnd(setFrom)(e.target.value)}
        />
        <TextField
          label="To"
          type="date"
          size="small"
          sx={{ width: 160 }}
          InputLabelProps={{ shrink: true }}
          value={to}
          onChange={(e) => resetPageAnd(setTo)(e.target.value)}
        />
        {hasActiveFilters && (
          <Typography
            component="button"
            onClick={clearFilters}
            sx={{
              color: "primary.main",
              background: "none",
              border: "none",
              cursor: "pointer",
              fontSize: "0.875rem",
              alignSelf: "center",
            }}
          >
            Clear filters
          </Typography>
        )}
      </Stack>

      <Card sx={{ height: 560, p: 1 }}>
        <DataGrid
          rows={data?.content ?? []}
          columns={columns}
          loading={isLoading}
          paginationMode="server"
          rowCount={data?.page.totalElements ?? 0}
          paginationModel={{ page, pageSize }}
          onPaginationModelChange={(model) => {
            setPage(model.page);
            setPageSize(model.pageSize);
          }}
          pageSizeOptions={[10, 25, 50]}
          disableRowSelectionOnClick
          sx={{ border: "none" }}
          onRowClick={(params: GridRowParams<Payment>) => setSelectedPayment(params.row)}
          slots={{
            noRowsOverlay: () => (
              <Box sx={{ display: "flex", alignItems: "center", justifyContent: "center", height: "100%" }}>
                <Typography color="text.secondary">
                  {hasActiveFilters ? "No payments match these filters." : "No payments recorded yet."}
                </Typography>
              </Box>
            ),
          }}
        />
      </Card>
      <Dialog open={selectedPayment !== null} onClose={() => setSelectedPayment(null)} maxWidth="sm" fullWidth>
        <DialogTitle>Allocations for {selectedPayment?.paymentNumber ?? "this payment"}</DialogTitle>
        <DialogContent>
          {selectedPayment && selectedPayment.allocations.length === 0 ? (
            <Typography color="text.secondary">No invoice allocations recorded for this payment.</Typography>
          ) : (
            <List dense>
              {selectedPayment?.allocations.map((allocation) => (
                <ListItem key={allocation.invoiceId}>
                  <ListItemText primary={allocation.invoiceNumber} secondary={`Allocated: ${allocation.allocatedAmount}`} />
                </ListItem>
              ))}
            </List>
          )}
        </DialogContent>
      </Dialog>
      <Snackbar open={toast !== null} autoHideDuration={6000} onClose={() => setToast(null)}>
        {toast ? (
          <Alert severity={toast.severity} onClose={() => setToast(null)} sx={{ width: "100%" }}>
            {toast.message}
          </Alert>
        ) : undefined}
      </Snackbar>
    </Box>
  );
}
