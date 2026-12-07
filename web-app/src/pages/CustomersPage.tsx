import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { DataGrid, type GridColDef } from "@mui/x-data-grid";
import ReceiptLongIcon from "@mui/icons-material/ReceiptLong";
import PaymentsIcon from "@mui/icons-material/Payments";
import {
  Alert,
  Box,
  Button,
  Card,
  Checkbox,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormControlLabel,
  IconButton,
  Stack,
  TextField,
  Tooltip,
  Typography,
} from "@mui/material";
import { useForm } from "react-hook-form";
import {
  activateCustomer,
  createCustomer,
  deactivateCustomer,
  listCustomers,
  updateCustomer,
  type CreateCustomerRequest,
  type UpdateCustomerRequest,
} from "../api/customers";
import type { Customer } from "../api/types";
import { extractErrorMessage } from "../api/client";
import { useDebouncedValue } from "../hooks/useDebouncedValue";

export function CustomersPage() {
  const navigate = useNavigate();
  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState(10);
  const [search, setSearch] = useState("");
  const [hasOutstandingBalance, setHasOutstandingBalance] = useState(false);
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editingCustomer, setEditingCustomer] = useState<Customer | null>(null);
  const queryClient = useQueryClient();
  const debouncedSearch = useDebouncedValue(search);

  const { data, isLoading } = useQuery({
    queryKey: ["customers", page, pageSize, debouncedSearch, hasOutstandingBalance],
    queryFn: () =>
      listCustomers(page, pageSize, debouncedSearch || undefined, hasOutstandingBalance || undefined),
  });

  const toggleStatusMutation = useMutation({
    mutationFn: (customer: Customer) =>
      customer.status === "ACTIVE" ? deactivateCustomer(customer.id) : activateCustomer(customer.id),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["customers"] }),
  });

  const columns: GridColDef<Customer>[] = [
    { field: "customerCode", headerName: "Code", width: 130 },
    { field: "name", headerName: "Name", flex: 1, minWidth: 180 },
    { field: "contactPerson", headerName: "Contact", width: 150 },
    { field: "mobile", headerName: "Mobile", width: 140 },
    { field: "assignedSalesmanName", headerName: "Salesman", width: 150 },
    { field: "outstandingBalance", headerName: "Outstanding", width: 130 },
    {
      field: "status",
      headerName: "Status",
      width: 120,
      renderCell: (params) => (
        <Chip
          size="small"
          label={params.value}
          color={params.value === "ACTIVE" ? "success" : "default"}
        />
      ),
    },
    {
      field: "actions",
      headerName: "",
      width: 260,
      sortable: false,
      renderCell: (params) => (
        <Stack direction="row" spacing={0.5} alignItems="center">
          <Tooltip title="View invoices">
            <IconButton
              size="small"
              onClick={() =>
                navigate(`/invoices?customerId=${params.row.id}&customerName=${encodeURIComponent(params.row.name)}`)
              }
            >
              <ReceiptLongIcon fontSize="small" />
            </IconButton>
          </Tooltip>
          <Tooltip title="View payments">
            <IconButton
              size="small"
              onClick={() =>
                navigate(`/payments?customerId=${params.row.id}&customerName=${encodeURIComponent(params.row.name)}`)
              }
            >
              <PaymentsIcon fontSize="small" />
            </IconButton>
          </Tooltip>
          <Button size="small" onClick={() => setEditingCustomer(params.row)}>
            Edit
          </Button>
          <Button
            size="small"
            onClick={() => toggleStatusMutation.mutate(params.row)}
            disabled={toggleStatusMutation.isPending}
          >
            {params.row.status === "ACTIVE" ? "Deactivate" : "Activate"}
          </Button>
        </Stack>
      ),
    },
  ];

  return (
    <Box>
      <Stack direction="row" justifyContent="space-between" alignItems="center" sx={{ mb: 2 }}>
        <Typography variant="h5">Customers</Typography>
        <Button variant="contained" onClick={() => setDialogOpen(true)}>
          New Customer
        </Button>
      </Stack>
      <Stack direction="row" spacing={2} alignItems="center" sx={{ mb: 2 }}>
        <TextField
          label="Search by name, code, or mobile"
          size="small"
          value={search}
          onChange={(e) => {
            setSearch(e.target.value);
            setPage(0);
          }}
          sx={{ width: 300 }}
        />
        <FormControlLabel
          control={
            <Checkbox
              checked={hasOutstandingBalance}
              onChange={(e) => {
                setHasOutstandingBalance(e.target.checked);
                setPage(0);
              }}
            />
          }
          label="Outstanding balance only"
        />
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
      <CreateCustomerDialog
        open={dialogOpen}
        onClose={() => setDialogOpen(false)}
        onCreated={() => queryClient.invalidateQueries({ queryKey: ["customers"] })}
      />
      <EditCustomerDialog
        customer={editingCustomer}
        onClose={() => setEditingCustomer(null)}
        onUpdated={() => queryClient.invalidateQueries({ queryKey: ["customers"] })}
      />
    </Box>
  );
}

function CreateCustomerDialog({
  open,
  onClose,
  onCreated,
}: {
  open: boolean;
  onClose: () => void;
  onCreated: () => void;
}) {
  const { register, handleSubmit, reset, formState } = useForm<CreateCustomerRequest>();
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const mutation = useMutation({
    mutationFn: createCustomer,
    onSuccess: () => {
      onCreated();
      reset();
      onClose();
    },
    onError: (error) => setErrorMessage(extractErrorMessage(error)),
  });

  function handleClose() {
    setErrorMessage(null);
    reset();
    onClose();
  }

  return (
    <Dialog open={open} onClose={handleClose} maxWidth="sm" fullWidth>
      <DialogTitle>New Customer</DialogTitle>
      <Box component="form" onSubmit={handleSubmit((values) => mutation.mutate(values))}>
        <DialogContent>
          {errorMessage && (
            <Alert severity="error" sx={{ mb: 2 }}>
              {errorMessage}
            </Alert>
          )}
          <Stack spacing={2}>
            <TextField label="Name" required fullWidth {...register("name", { required: true })} />
            <TextField label="Contact Person" fullWidth {...register("contactPerson")} />
            <TextField label="Mobile" fullWidth {...register("mobile")} />
            <TextField label="WhatsApp Number" fullWidth {...register("whatsappNumber")} />
            <TextField label="Email" type="email" fullWidth {...register("email")} />
            <TextField
              label="Credit Limit"
              type="number"
              fullWidth
              {...register("creditLimit", { valueAsNumber: true })}
            />
            <TextField
              label="Payment Terms (days)"
              type="number"
              fullWidth
              {...register("paymentTermsDays", { valueAsNumber: true })}
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={handleClose}>Cancel</Button>
          <Button type="submit" variant="contained" disabled={formState.isSubmitting || mutation.isPending}>
            Create
          </Button>
        </DialogActions>
      </Box>
    </Dialog>
  );
}

function EditCustomerDialog({
  customer,
  onClose,
  onUpdated,
}: {
  customer: Customer | null;
  onClose: () => void;
  onUpdated: () => void;
}) {
  const { register, handleSubmit, reset, formState } = useForm<UpdateCustomerRequest>();
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  useEffect(() => {
    if (customer) {
      reset({
        name: customer.name,
        contactPerson: customer.contactPerson ?? "",
        mobile: customer.mobile ?? "",
        whatsappNumber: customer.whatsappNumber ?? "",
        email: customer.email ?? "",
        taxRegistrationNo: customer.taxRegistrationNo ?? "",
        creditLimit: Number(customer.creditLimit),
        paymentTermsDays: customer.paymentTermsDays,
        assignedSalesmanId: customer.assignedSalesmanId,
      });
    }
  }, [customer, reset]);

  const mutation = useMutation({
    mutationFn: (payload: UpdateCustomerRequest) => updateCustomer(customer!.id, payload),
    onSuccess: () => {
      onUpdated();
      onClose();
    },
    onError: (error) => setErrorMessage(extractErrorMessage(error)),
  });

  function handleClose() {
    setErrorMessage(null);
    onClose();
  }

  return (
    <Dialog open={customer !== null} onClose={handleClose} maxWidth="sm" fullWidth>
      <DialogTitle>Edit Customer</DialogTitle>
      <Box component="form" onSubmit={handleSubmit((values) => mutation.mutate(values))}>
        <DialogContent>
          {errorMessage && (
            <Alert severity="error" sx={{ mb: 2 }}>
              {errorMessage}
            </Alert>
          )}
          <Stack spacing={2}>
            <TextField label="Name" required fullWidth {...register("name", { required: true })} />
            <TextField label="Contact Person" fullWidth {...register("contactPerson")} />
            <TextField label="Mobile" fullWidth {...register("mobile")} />
            <TextField label="WhatsApp Number" fullWidth {...register("whatsappNumber")} />
            <TextField label="Email" type="email" fullWidth {...register("email")} />
            <TextField label="Tax Registration No." fullWidth {...register("taxRegistrationNo")} />
            <TextField
              label="Credit Limit"
              type="number"
              fullWidth
              {...register("creditLimit", { valueAsNumber: true })}
            />
            <TextField
              label="Payment Terms (days)"
              type="number"
              fullWidth
              {...register("paymentTermsDays", { valueAsNumber: true })}
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={handleClose}>Cancel</Button>
          <Button type="submit" variant="contained" disabled={formState.isSubmitting || mutation.isPending}>
            Save
          </Button>
        </DialogActions>
      </Box>
    </Dialog>
  );
}
