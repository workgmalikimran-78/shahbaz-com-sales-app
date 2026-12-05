import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { DataGrid, type GridColDef } from "@mui/x-data-grid";
import {
  Alert,
  Box,
  Button,
  Card,
  Checkbox,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormControlLabel,
  MenuItem,
  Stack,
  TextField,
  Typography,
} from "@mui/material";
import { useForm } from "react-hook-form";
import { adjustStock, listInventory, type StockAdjustmentRequest } from "../api/inventory";
import { listProducts } from "../api/products";
import { listWarehouses } from "../api/warehouses";
import type { Inventory } from "../api/types";
import { extractErrorMessage } from "../api/client";

export function InventoryPage() {
  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState(10);
  const [dialogOpen, setDialogOpen] = useState(false);
  const queryClient = useQueryClient();

  const { data, isLoading } = useQuery({
    queryKey: ["inventory", page, pageSize],
    queryFn: () => listInventory(page, pageSize),
  });

  const columns: GridColDef<Inventory>[] = [
    { field: "productName", headerName: "Product", flex: 1, minWidth: 180 },
    { field: "warehouseName", headerName: "Warehouse", width: 160 },
    { field: "quantityOnHand", headerName: "On Hand", width: 110 },
    { field: "reservedQuantity", headerName: "Reserved", width: 110 },
    { field: "availableQuantity", headerName: "Available", width: 110 },
  ];

  return (
    <Box>
      <Stack direction="row" justifyContent="space-between" alignItems="center" sx={{ mb: 2 }}>
        <Typography variant="h5">Inventory</Typography>
        <Button variant="contained" onClick={() => setDialogOpen(true)}>
          Adjust Stock
        </Button>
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
      <StockAdjustmentDialog
        open={dialogOpen}
        onClose={() => setDialogOpen(false)}
        onAdjusted={() => queryClient.invalidateQueries({ queryKey: ["inventory"] })}
      />
    </Box>
  );
}

function StockAdjustmentDialog({
  open,
  onClose,
  onAdjusted,
}: {
  open: boolean;
  onClose: () => void;
  onAdjusted: () => void;
}) {
  const { register, handleSubmit, reset, formState } = useForm<StockAdjustmentRequest>({
    defaultValues: { allowNegative: false },
  });
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const { data: products } = useQuery({ queryKey: ["products", "all"], queryFn: () => listProducts(0, 200) });
  const { data: warehouses } = useQuery({ queryKey: ["warehouses"], queryFn: listWarehouses });

  const mutation = useMutation({
    mutationFn: adjustStock,
    onSuccess: () => {
      onAdjusted();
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
      <DialogTitle>Adjust Stock</DialogTitle>
      <Box component="form" onSubmit={handleSubmit((values) => mutation.mutate(values))}>
        <DialogContent>
          {errorMessage && (
            <Alert severity="error" sx={{ mb: 2 }}>
              {errorMessage}
            </Alert>
          )}
          <Stack spacing={2}>
            <TextField
              label="Product"
              select
              required
              fullWidth
              defaultValue=""
              {...register("productId", { required: true })}
            >
              {products?.content.map((product) => (
                <MenuItem key={product.id} value={product.id}>
                  {product.name} ({product.sku})
                </MenuItem>
              ))}
            </TextField>
            <TextField
              label="Warehouse"
              select
              required
              fullWidth
              defaultValue=""
              {...register("warehouseId", { required: true })}
            >
              {warehouses?.map((warehouse) => (
                <MenuItem key={warehouse.id} value={warehouse.id}>
                  {warehouse.name}
                </MenuItem>
              ))}
            </TextField>
            <TextField
              label="Delta (use a negative number to decrement)"
              type="number"
              required
              fullWidth
              {...register("delta", { required: true, valueAsNumber: true })}
            />
            <TextField label="Notes" fullWidth {...register("notes")} />
            <FormControlLabel
              control={<Checkbox {...register("allowNegative")} />}
              label="Allow resulting quantity to go negative"
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={handleClose}>Cancel</Button>
          <Button type="submit" variant="contained" disabled={formState.isSubmitting || mutation.isPending}>
            Apply
          </Button>
        </DialogActions>
      </Box>
    </Dialog>
  );
}
