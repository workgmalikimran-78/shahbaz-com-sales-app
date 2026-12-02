import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { DataGrid, type GridColDef, type GridRowParams } from "@mui/x-data-grid";
import {
  Box,
  Dialog,
  DialogContent,
  DialogTitle,
  List,
  ListItem,
  ListItemText,
  Stack,
  Typography,
} from "@mui/material";
import { listPayments } from "../api/payments";
import type { Payment } from "../api/types";

export function PaymentsPage() {
  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState(10);
  const [selectedPayment, setSelectedPayment] = useState<Payment | null>(null);

  const { data, isLoading } = useQuery({
    queryKey: ["payments", page, pageSize],
    queryFn: () => listPayments(page, pageSize),
  });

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
      <Box sx={{ height: 560 }}>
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
          onRowClick={(params: GridRowParams<Payment>) => setSelectedPayment(params.row)}
        />
      </Box>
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
    </Box>
  );
}
