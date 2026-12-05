import { useEffect, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { DataGrid, type GridColDef, type GridSortModel } from "@mui/x-data-grid";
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
  MenuItem,
  Stack,
  TextField,
  Typography,
} from "@mui/material";
import { Controller, useForm } from "react-hook-form";
import {
  createProduct,
  discontinueProduct,
  listProductCategories,
  listProducts,
  reactivateProduct,
  updateProduct,
  type CreateProductRequest,
  type UpdateProductRequest,
} from "../api/products";
import type { Product } from "../api/types";
import { extractErrorMessage } from "../api/client";
import { useDebouncedValue } from "../hooks/useDebouncedValue";

// The backend also accepts sort=availableStock,<dir> (used by the mobile app's "Stock" sort
// chip), but this grid has no bound stock-quantity column to click-to-sort on yet - min stock
// LEVEL (a reorder threshold) isn't the same thing as actual on-hand quantity, which lives in
// Inventory, not Product. Wiring a live stock column here is tracked separately.
const SORTABLE_FIELDS: Record<string, string> = {
  name: "name",
  salePrice: "salePrice",
};

export function ProductsPage() {
  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState(10);
  const [search, setSearch] = useState("");
  const [categoryId, setCategoryId] = useState("");
  const [inStockOnly, setInStockOnly] = useState(false);
  const [sortModel, setSortModel] = useState<GridSortModel>([]);
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editingProduct, setEditingProduct] = useState<Product | null>(null);
  const queryClient = useQueryClient();
  const debouncedSearch = useDebouncedValue(search);

  const sort =
    sortModel.length > 0 && SORTABLE_FIELDS[sortModel[0].field]
      ? `${SORTABLE_FIELDS[sortModel[0].field]},${sortModel[0].sort ?? "asc"}`
      : undefined;

  const { data: categories } = useQuery({ queryKey: ["product-categories"], queryFn: listProductCategories });

  const { data, isLoading } = useQuery({
    queryKey: ["products", page, pageSize, debouncedSearch, categoryId, inStockOnly, sort],
    queryFn: () =>
      listProducts(page, pageSize, {
        search: debouncedSearch || undefined,
        categoryId: categoryId || undefined,
        inStockOnly: inStockOnly || undefined,
        sort,
      }),
  });

  const toggleStatusMutation = useMutation({
    mutationFn: (product: Product) =>
      product.status === "ACTIVE" ? discontinueProduct(product.id) : reactivateProduct(product.id),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["products"] }),
  });

  const columns: GridColDef<Product>[] = [
    { field: "sku", headerName: "SKU", width: 150 },
    { field: "name", headerName: "Name", flex: 1, minWidth: 180 },
    { field: "categoryName", headerName: "Category", width: 150 },
    { field: "uom", headerName: "UoM", width: 90 },
    { field: "salePrice", headerName: "Sale Price", width: 110 },
    { field: "minStockLevel", headerName: "Min Stock", width: 110 },
    {
      field: "status",
      headerName: "Status",
      width: 130,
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
          <Button size="small" onClick={() => setEditingProduct(params.row)}>
            Edit
          </Button>
          <Button size="small" onClick={() => toggleStatusMutation.mutate(params.row)}>
            {params.row.status === "ACTIVE" ? "Discontinue" : "Reactivate"}
          </Button>
        </Stack>
      ),
    },
  ];

  return (
    <Box>
      <Stack direction="row" justifyContent="space-between" alignItems="center" sx={{ mb: 2 }}>
        <Typography variant="h5">Products</Typography>
        <Button variant="contained" onClick={() => setDialogOpen(true)}>
          New Product
        </Button>
      </Stack>
      <Stack direction="row" spacing={2} alignItems="center" sx={{ mb: 2 }}>
        <TextField
          label="Search by name, SKU, or barcode"
          size="small"
          value={search}
          onChange={(e) => {
            setSearch(e.target.value);
            setPage(0);
          }}
          sx={{ width: 300 }}
        />
        <TextField
          label="Category"
          select
          size="small"
          value={categoryId}
          onChange={(e) => {
            setCategoryId(e.target.value);
            setPage(0);
          }}
          sx={{ width: 180 }}
        >
          <MenuItem value="">All categories</MenuItem>
          {categories?.map((category) => (
            <MenuItem key={category.id} value={category.id}>
              {category.name}
            </MenuItem>
          ))}
        </TextField>
        <FormControlLabel
          control={
            <Checkbox
              checked={inStockOnly}
              onChange={(e) => {
                setInStockOnly(e.target.checked);
                setPage(0);
              }}
            />
          }
          label="In stock only"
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
          sortingMode="server"
          sortModel={sortModel}
          onSortModelChange={setSortModel}
          disableRowSelectionOnClick
          sx={{ border: "none" }}
        />
      </Card>
      <CreateProductDialog
        open={dialogOpen}
        onClose={() => setDialogOpen(false)}
        onCreated={() => queryClient.invalidateQueries({ queryKey: ["products"] })}
      />
      <EditProductDialog
        product={editingProduct}
        onClose={() => setEditingProduct(null)}
        onUpdated={() => queryClient.invalidateQueries({ queryKey: ["products"] })}
      />
    </Box>
  );
}

function CreateProductDialog({
  open,
  onClose,
  onCreated,
}: {
  open: boolean;
  onClose: () => void;
  onCreated: () => void;
}) {
  const { register, handleSubmit, reset, formState } = useForm<CreateProductRequest>();
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const { data: categories } = useQuery({ queryKey: ["product-categories"], queryFn: listProductCategories });

  const mutation = useMutation({
    mutationFn: createProduct,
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
      <DialogTitle>New Product</DialogTitle>
      <Box component="form" onSubmit={handleSubmit((values) => mutation.mutate(values))}>
        <DialogContent>
          {errorMessage && (
            <Alert severity="error" sx={{ mb: 2 }}>
              {errorMessage}
            </Alert>
          )}
          <Stack spacing={2}>
            <TextField label="SKU" required fullWidth {...register("sku", { required: true })} />
            <TextField label="Barcode" fullWidth {...register("barcode")} />
            <TextField label="Name" required fullWidth {...register("name", { required: true })} />
            <TextField label="Description" fullWidth multiline rows={2} {...register("description")} />
            <TextField label="Category" select fullWidth defaultValue="" {...register("categoryId")}>
              <MenuItem value="">(none)</MenuItem>
              {categories?.map((category) => (
                <MenuItem key={category.id} value={category.id}>
                  {category.name}
                </MenuItem>
              ))}
            </TextField>
            <TextField label="Unit of Measure" fullWidth defaultValue="EACH" {...register("uom")} />
            <TextField
              label="Purchase Price"
              type="number"
              fullWidth
              {...register("purchasePrice", { valueAsNumber: true })}
            />
            <TextField
              label="Sale Price"
              type="number"
              fullWidth
              {...register("salePrice", { valueAsNumber: true })}
            />
            <TextField
              label="Tax Rate %"
              type="number"
              fullWidth
              {...register("taxRatePercent", { valueAsNumber: true })}
            />
            <TextField
              label="Min Stock Level"
              type="number"
              fullWidth
              {...register("minStockLevel", { valueAsNumber: true })}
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

function EditProductDialog({
  product,
  onClose,
  onUpdated,
}: {
  product: Product | null;
  onClose: () => void;
  onUpdated: () => void;
}) {
  const { register, handleSubmit, reset, control, formState } = useForm<UpdateProductRequest>();
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const { data: categories } = useQuery({ queryKey: ["product-categories"], queryFn: listProductCategories });

  useEffect(() => {
    if (product) {
      reset({
        name: product.name,
        description: product.description ?? "",
        categoryId: product.categoryId ?? "",
        uom: product.uom,
        purchasePrice: Number(product.purchasePrice),
        salePrice: Number(product.salePrice),
        taxRatePercent: Number(product.taxRatePercent),
        minStockLevel: Number(product.minStockLevel),
      });
    }
  }, [product, reset]);

  const mutation = useMutation({
    mutationFn: (payload: UpdateProductRequest) => updateProduct(product!.id, payload),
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
    <Dialog open={product !== null} onClose={handleClose} maxWidth="sm" fullWidth>
      <DialogTitle>Edit Product {product ? `(${product.sku})` : ""}</DialogTitle>
      <Box component="form" onSubmit={handleSubmit((values) => mutation.mutate(values))}>
        <DialogContent>
          {errorMessage && (
            <Alert severity="error" sx={{ mb: 2 }}>
              {errorMessage}
            </Alert>
          )}
          <Stack spacing={2}>
            <TextField label="Name" required fullWidth {...register("name", { required: true })} />
            <TextField label="Description" fullWidth multiline rows={2} {...register("description")} />
            <Controller
              name="categoryId"
              control={control}
              defaultValue=""
              render={({ field }) => (
                <TextField label="Category" select fullWidth {...field} value={field.value ?? ""}>
                  <MenuItem value="">(none)</MenuItem>
                  {categories?.map((category) => (
                    <MenuItem key={category.id} value={category.id}>
                      {category.name}
                    </MenuItem>
                  ))}
                </TextField>
              )}
            />
            <TextField label="Unit of Measure" fullWidth {...register("uom")} />
            <TextField
              label="Purchase Price"
              type="number"
              fullWidth
              {...register("purchasePrice", { valueAsNumber: true })}
            />
            <TextField
              label="Sale Price"
              type="number"
              fullWidth
              {...register("salePrice", { valueAsNumber: true })}
            />
            <TextField
              label="Tax Rate %"
              type="number"
              fullWidth
              {...register("taxRatePercent", { valueAsNumber: true })}
            />
            <TextField
              label="Min Stock Level"
              type="number"
              fullWidth
              {...register("minStockLevel", { valueAsNumber: true })}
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
