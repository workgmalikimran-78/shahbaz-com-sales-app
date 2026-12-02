import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import EditIcon from "@mui/icons-material/Edit";
import {
  Alert,
  Box,
  Button,
  IconButton,
  List,
  ListItem,
  ListItemText,
  Stack,
  TextField,
  Typography,
} from "@mui/material";
import { createProductCategory, listProductCategories, updateProductCategory } from "../api/products";
import { extractErrorMessage } from "../api/client";
import type { ProductCategory } from "../api/types";

export function CategoriesPage() {
  const [name, setName] = useState("");
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [editingCategory, setEditingCategory] = useState<ProductCategory | null>(null);
  const [editingName, setEditingName] = useState("");
  const queryClient = useQueryClient();

  const { data: categories, isLoading } = useQuery({
    queryKey: ["product-categories"],
    queryFn: listProductCategories,
  });

  const createMutation = useMutation({
    mutationFn: () => createProductCategory(name),
    onSuccess: () => {
      setName("");
      setErrorMessage(null);
      queryClient.invalidateQueries({ queryKey: ["product-categories"] });
    },
    onError: (error) => setErrorMessage(extractErrorMessage(error)),
  });

  const updateMutation = useMutation({
    mutationFn: () => updateProductCategory(editingCategory!.id, editingName, editingCategory!.parentCategoryId),
    onSuccess: () => {
      setEditingCategory(null);
      setErrorMessage(null);
      queryClient.invalidateQueries({ queryKey: ["product-categories"] });
    },
    onError: (error) => setErrorMessage(extractErrorMessage(error)),
  });

  function startEditing(category: ProductCategory) {
    setEditingCategory(category);
    setEditingName(category.name);
    setErrorMessage(null);
  }

  return (
    <Box maxWidth={480}>
      <Typography variant="h5" gutterBottom>
        Product Categories
      </Typography>
      <Stack
        direction="row"
        spacing={1}
        component="form"
        sx={{ mb: 2 }}
        onSubmit={(e) => {
          e.preventDefault();
          if (name.trim()) {
            createMutation.mutate();
          }
        }}
      >
        <TextField
          size="small"
          label="New category name"
          value={name}
          onChange={(e) => setName(e.target.value)}
          fullWidth
        />
        <Button type="submit" variant="contained" disabled={createMutation.isPending || !name.trim()}>
          Add
        </Button>
      </Stack>
      {errorMessage && (
        <Alert severity="error" sx={{ mb: 2 }}>
          {errorMessage}
        </Alert>
      )}
      <List>
        {!isLoading &&
          categories?.map((category) =>
            editingCategory?.id === category.id ? (
              <ListItem
                key={category.id}
                divider
                component="form"
                onSubmit={(e) => {
                  e.preventDefault();
                  if (editingName.trim()) {
                    updateMutation.mutate();
                  }
                }}
              >
                <Stack direction="row" spacing={1} alignItems="center" sx={{ width: "100%" }}>
                  <TextField
                    size="small"
                    value={editingName}
                    onChange={(e) => setEditingName(e.target.value)}
                    fullWidth
                    autoFocus
                  />
                  <Button type="submit" size="small" disabled={updateMutation.isPending || !editingName.trim()}>
                    Save
                  </Button>
                  <Button size="small" onClick={() => setEditingCategory(null)}>
                    Cancel
                  </Button>
                </Stack>
              </ListItem>
            ) : (
              <ListItem
                key={category.id}
                divider
                secondaryAction={
                  <IconButton edge="end" size="small" onClick={() => startEditing(category)}>
                    <EditIcon fontSize="small" />
                  </IconButton>
                }
              >
                <ListItemText primary={category.name} />
              </ListItem>
            ),
          )}
        {!isLoading && categories?.length === 0 && (
          <Typography color="text.secondary">No categories yet.</Typography>
        )}
      </List>
    </Box>
  );
}
