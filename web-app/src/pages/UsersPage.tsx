import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { DataGrid, type GridColDef } from "@mui/x-data-grid";
import { Box, Button, Chip, Stack, Typography } from "@mui/material";
import { activateUser, deactivateUser, listUsers } from "../api/users";
import type { UserSummary } from "../api/types";

export function UsersPage() {
  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState(10);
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
        />
      </Box>
    </Box>
  );
}
