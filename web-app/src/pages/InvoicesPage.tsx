import { useState } from "react";
import { useMutation, useQuery } from "@tanstack/react-query";
import { DataGrid, type GridColDef } from "@mui/x-data-grid";
import PrintIcon from "@mui/icons-material/Print";
import EmailIcon from "@mui/icons-material/Email";
import WhatsAppIcon from "@mui/icons-material/WhatsApp";
import { Alert, Box, Card, Chip, IconButton, Snackbar, Stack, Tooltip, Typography } from "@mui/material";
import { getInvoicePdfBlobUrl, listInvoices, sendInvoiceEmail, sendInvoiceWhatsApp } from "../api/invoices";
import { extractErrorMessage } from "../api/client";
import type { Invoice } from "../api/types";

const STATUS_COLOR: Record<Invoice["status"], "success" | "warning" | "default" | "error"> = {
  PAID: "success",
  PARTIALLY_PAID: "warning",
  ISSUED: "default",
  VOID: "error",
};

export function InvoicesPage() {
  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState(10);
  const [toast, setToast] = useState<{ severity: "success" | "warning" | "error"; message: string } | null>(null);

  const { data, isLoading } = useQuery({
    queryKey: ["invoices", page, pageSize],
    queryFn: () => listInvoices(page, pageSize),
  });

  const printMutation = useMutation({
    mutationFn: getInvoicePdfBlobUrl,
    onSuccess: (url) => {
      window.open(url, "_blank", "noopener,noreferrer");
      setTimeout(() => URL.revokeObjectURL(url), 60_000);
    },
    onError: (error) => setToast({ severity: "error", message: extractErrorMessage(error) }),
  });

  const emailMutation = useMutation({
    mutationFn: sendInvoiceEmail,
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
    mutationFn: sendInvoiceWhatsApp,
    onSuccess: (result) => {
      setToast({
        severity: result.whatsappSent ? "success" : "warning",
        message: result.whatsappSent
          ? `sent to ${result.whatsappNumber}`
          : result.whatsappError ?? "not sent",
      });
    },
    onError: (error) => setToast({ severity: "error", message: extractErrorMessage(error) }),
  });

  const columns: GridColDef<Invoice>[] = [
    { field: "invoiceNumber", headerName: "Invoice #", width: 150 },
    { field: "customerName", headerName: "Customer", flex: 1, minWidth: 180 },
    {
      field: "status",
      headerName: "Status",
      width: 140,
      renderCell: (params) => (
        <Chip size="small" label={params.value} color={STATUS_COLOR[params.value as Invoice["status"]]} />
      ),
    },
    { field: "totalAmount", headerName: "Total", width: 110 },
    { field: "amountPaid", headerName: "Paid", width: 110 },
    { field: "balanceDue", headerName: "Balance Due", width: 130 },
    { field: "dueDate", headerName: "Due Date", width: 130, valueGetter: (_, row) => row.dueDate ?? "—" },
    {
      field: "actions",
      headerName: "",
      width: 140,
      sortable: false,
      filterable: false,
      renderCell: (params) => (
        <Stack direction="row">
          <Tooltip title="Print invoice">
            <IconButton size="small" onClick={() => printMutation.mutate(params.row.id)}>
              <PrintIcon fontSize="small" />
            </IconButton>
          </Tooltip>
          <Tooltip title="Email invoice to customer">
            <IconButton size="small" onClick={() => emailMutation.mutate(params.row.id)}>
              <EmailIcon fontSize="small" />
            </IconButton>
          </Tooltip>
          <Tooltip title="Send invoice to customer on WhatsApp">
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
        Invoices
      </Typography>
      <Stack direction="row" sx={{ mb: 2 }}>
        <Typography variant="body2" color="text.secondary">
          Invoices are generated automatically when a salesman posts a sale in the mobile app — this is a
          management view, not an entry point.
        </Typography>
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
        />
      </Card>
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
