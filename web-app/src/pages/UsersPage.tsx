import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { DataGrid, type GridColDef } from "@mui/x-data-grid";
import {
  Alert,
  Autocomplete,
  Box,
  Button,
  Card,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Stack,
  TextField,
  Typography,
} from "@mui/material";
import { Controller, useForm } from "react-hook-form";
import { activateUser, createUser, deactivateUser, listUsers, type CreateUserRequest } from "../api/users";
import { listRoles } from "../api/roles";
import { extractErrorMessage } from "../api/client";
import type { UserSummary } from "../api/types";

export function UsersPage() {
  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState(10);
  const [dialogOpen, setDialogOpen] = useState(false);
  const queryClient = useQueryClient();

  const { data, isLoading } = useQuery({
    queryKey: ["users", page, pageSize],
    queryFn: () => listUsers(page, pageSize),
  });

  const toggleStatusMutation = useMutation({
    mutationFn: (user: UserSummary) =>
      user.status === "ACTIVE" ? deactivateUser(user.id) : activateUser(user.id),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["users"] }),
  });

  const columns: GridColDef<UserSummary>[] = [
    { field: "username", headerName: "Username", width: 160 },
    { field: "fullName", headerName: "Full Name", flex: 1, minWidth: 180 },
    { field: "email", headerName: "Email", flex: 1, minWidth: 200 },
    {
      field: "roles",
      headerName: "Roles",
      width: 220,
      renderCell: (params) => params.value.join(", "),
    },
    {
      field: "status",
      headerName: "Status",
      width: 130,
      renderCell: (params) => (
        <Chip
          size="small"
          label={params.value}
          color={params.value === "ACTIVE" ? "success" : params.value === "LOCKED" ? "error" : "default"}
        />
      ),
    },
    {
      field: "actions",
      headerName: "",
      width: 140,
      sortable: false,
      renderCell: (params) => (
        <Button size="small" onClick={() => toggleStatusMutation.mutate(params.row)}>
          {params.row.status === "ACTIVE" ? "Deactivate" : "Activate"}
        </Button>
      ),
    },
  ];

  return (
    <Box>
      <Stack direction="row" justifyContent="space-between" alignItems="center" sx={{ mb: 2 }}>
        <Typography variant="h5">Users</Typography>
        <Button variant="contained" onClick={() => setDialogOpen(true)}>
          New User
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
      <CreateUserDialog
        open={dialogOpen}
        onClose={() => setDialogOpen(false)}
        onCreated={() => queryClient.invalidateQueries({ queryKey: ["users"] })}
      />
    </Box>
  );
}

function CreateUserDialog({ open, onClose, onCreated }: { open: boolean; onClose: () => void; onCreated: () => void }) {
  const { register, handleSubmit, reset, control, formState } = useForm<CreateUserRequest>({
    defaultValues: { roleCodes: [] },
  });
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const { data: roles } = useQuery({ queryKey: ["roles"], queryFn: listRoles, enabled: open });

  const mutation = useMutation({
    mutationFn: createUser,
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
      <DialogTitle>New User</DialogTitle>
      <Box component="form" onSubmit={handleSubmit((values) => mutation.mutate(values))}>
        <DialogContent>
          {errorMessage && (
            <Alert severity="error" sx={{ mb: 2 }}>
              {errorMessage}
            </Alert>
          )}
          <Stack spacing={2}>
            <TextField label="Username" required fullWidth {...register("username", { required: true })} />
            <TextField label="Full Name" required fullWidth {...register("fullName", { required: true })} />
            <TextField label="Email" type="email" required fullWidth {...register("email", { required: true })} />
            <TextField label="Phone" fullWidth {...register("phone")} />
            <TextField
              label="Initial Password"
              type="password"
              required
              fullWidth
              helperText="At least 8 characters, with a letter and a digit."
              {...register("password", { required: true })}
            />
            <Controller
              name="roleCodes"
              control={control}
              rules={{ required: true }}
              render={({ field }) => (
                <Autocomplete
                  multiple
                  options={(roles ?? []).map((role) => role.code)}
                  value={field.value ?? []}
                  onChange={(_, value) => field.onChange(value)}
                  renderInput={(params) => (
                    <TextField {...params} label="Roles" required={(field.value ?? []).length === 0} />
                  )}
                />
              )}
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
