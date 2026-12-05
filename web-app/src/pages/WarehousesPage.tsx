import { useEffect, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { DataGrid, type GridColDef } from "@mui/x-data-grid";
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
  Stack,
  TextField,
  Typography,
} from "@mui/material";
import { useForm } from "react-hook-form";
import {
  activateWarehouse,
  createWarehouse,
  deactivateWarehouse,
  listWarehouses,
  updateWarehouse,
  type CreateWarehouseRequest,
  type UpdateWarehouseRequest,
} from "../api/warehouses";
import type { Warehouse } from "../api/types";
import { extractErrorMessage } from "../api/client";

export function WarehousesPage() {
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editingWarehouse, setEditingWarehouse] = useState<Warehouse | null>(null);
  const queryClient = useQueryClient();

  const { data: warehouses, isLoading } = useQuery({ queryKey: ["warehouses"], queryFn: listWarehouses });

  const toggleStatusMutation = useMutation({
    mutationFn: (warehouse: Warehouse) =>
      warehouse.status === "ACTIVE" ? deactivateWarehouse(warehouse.id) : activateWarehouse(warehouse.id),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["warehouses"] }),
  });

  const columns: GridColDef<Warehouse>[] = [
    { field: "code", headerName: "Code", width: 120 },
    { field: "name", headerName: "Name", flex: 1, minWidth: 180 },
    { field: "address", headerName: "Address", flex: 1, minWidth: 200 },
    {
      field: "defaultWarehouse",
      headerName: "Default",
      width: 100,
      renderCell: (params) => (params.value ? <Chip size="small" label="Default" color="primary" /> : null),
    },
    {
      field: "status",
      headerName: "Status",
      width: 120,
      renderCell: (params) => (
        <Chip size="small" label={params.value} color={params.value === "ACTIVE" ? "success" : "default"} />
      ),
    },
    {
      field: "actions",
      headerName: "",
      width: 190,
      sortable: false,
      renderCell: (params) => (
        <Stack direction="row" spacing={1}>
          <Button size="small" onClick={() => setEditingWarehouse(params.row)}>
            Edit
          </Button>
          <Button size="small" onClick={() => toggleStatusMutation.mutate(params.row)}>
            {params.row.status === "ACTIVE" ? "Deactivate" : "Activate"}
          </Button>
        </Stack>
      ),
    },
  ];

  return (
    <Box>
      <Stack direction="row" justifyContent="space-between" alignItems="center" sx={{ mb: 2 }}>
        <Typography variant="h5">Warehouses</Typography>
        <Button variant="contained" onClick={() => setDialogOpen(true)}>
          New Warehouse
        </Button>
      </Stack>
      <Card sx={{ height: 500, p: 1 }}>
        <DataGrid
          rows={warehouses ?? []}
          columns={columns}
          loading={isLoading}
          disableRowSelectionOnClick
          sx={{ border: "none" }}
        />
      </Card>
      <CreateWarehouseDialog
        open={dialogOpen}
        onClose={() => setDialogOpen(false)}
        onCreated={() => queryClient.invalidateQueries({ queryKey: ["warehouses"] })}
      />
      <EditWarehouseDialog
        warehouse={editingWarehouse}
        onClose={() => setEditingWarehouse(null)}
        onUpdated={() => queryClient.invalidateQueries({ queryKey: ["warehouses"] })}
      />
    </Box>
  );
}

function CreateWarehouseDialog({
  open,
  onClose,
  onCreated,
}: {
  open: boolean;
  onClose: () => void;
  onCreated: () => void;
}) {
  const { register, handleSubmit, reset, formState } = useForm<CreateWarehouseRequest>({
    defaultValues: { defaultWarehouse: false },
  });
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const mutation = useMutation({
    mutationFn: createWarehouse,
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
      <DialogTitle>New Warehouse</DialogTitle>
      <Box component="form" onSubmit={handleSubmit((values) => mutation.mutate(values))}>
        <DialogContent>
          {errorMessage && (
            <Alert severity="error" sx={{ mb: 2 }}>
              {errorMessage}
            </Alert>
          )}
          <Stack spacing={2}>
            <TextField label="Code" required fullWidth {...register("code", { required: true })} />
            <TextField label="Name" required fullWidth {...register("name", { required: true })} />
            <TextField label="Address" fullWidth {...register("address")} />
            <FormControlLabel control={<Checkbox {...register("defaultWarehouse")} />} label="Default warehouse" />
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

function EditWarehouseDialog({
  warehouse,
  onClose,
  onUpdated,
}: {
  warehouse: Warehouse | null;
  onClose: () => void;
  onUpdated: () => void;
}) {
  const { register, handleSubmit, reset, formState } = useForm<UpdateWarehouseRequest>();
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  useEffect(() => {
    if (warehouse) {
      reset({
        name: warehouse.name,
        address: warehouse.address ?? "",
        defaultWarehouse: warehouse.defaultWarehouse,
      });
    }
  }, [warehouse, reset]);

  const mutation = useMutation({
    mutationFn: (payload: UpdateWarehouseRequest) => updateWarehouse(warehouse!.id, payload),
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
    <Dialog open={warehouse !== null} onClose={handleClose} maxWidth="sm" fullWidth>
      <DialogTitle>Edit Warehouse {warehouse ? `(${warehouse.code})` : ""}</DialogTitle>
      <Box component="form" onSubmit={handleSubmit((values) => mutation.mutate(values))}>
        <DialogContent>
          {errorMessage && (
            <Alert severity="error" sx={{ mb: 2 }}>
              {errorMessage}
            </Alert>
          )}
          <Stack spacing={2}>
            <TextField label="Name" required fullWidth {...register("name", { required: true })} />
            <TextField label="Address" fullWidth {...register("address")} />
            <FormControlLabel control={<Checkbox {...register("defaultWarehouse")} />} label="Default warehouse" />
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
