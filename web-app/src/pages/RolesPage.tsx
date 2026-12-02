import { useQuery } from "@tanstack/react-query";
import { List, ListItem, ListItemText, Typography } from "@mui/material";
import { listRoles } from "../api/roles";

export function RolesPage() {
  const { data: roles, isLoading } = useQuery({ queryKey: ["roles"], queryFn: listRoles });

  return (
    <>
      <Typography variant="h5" gutterBottom>
        Roles
      </Typography>
      <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
        Reference data seeded by the backend. Fine-grained permission editing is not yet
        exposed through the API.
      </Typography>
      <List sx={{ maxWidth: 560 }}>
        {!isLoading &&
          roles?.map((role) => (
            <ListItem key={role.id} divider>
              <ListItemText primary={role.name} secondary={role.description ?? role.code} />
            </ListItem>
          ))}
      </List>
    </>
  );
}
