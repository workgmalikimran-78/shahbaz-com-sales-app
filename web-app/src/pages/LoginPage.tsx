import { useState } from "react";
import { useForm } from "react-hook-form";
import { Navigate, useLocation, useNavigate } from "react-router-dom";
import { Alert, Box, Button, Paper, TextField, Typography } from "@mui/material";
import { useAuth } from "../auth/AuthContext";
import { extractErrorMessage } from "../api/client";

interface LoginFormValues {
  username: string;
  password: string;
}

export function LoginPage() {
  const { login, isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    formState: { isSubmitting, errors },
  } = useForm<LoginFormValues>();

  if (isAuthenticated) {
    const from = (location.state as { from?: Location })?.from?.pathname ?? "/";
    return <Navigate to={from} replace />;
  }

  async function onSubmit(values: LoginFormValues) {
    setErrorMessage(null);
    try {
      await login(values.username, values.password);
      navigate("/", { replace: true });
    } catch (error) {
      setErrorMessage(extractErrorMessage(error));
    }
  }

  return (
    <Box
      display="flex"
      alignItems="center"
      justifyContent="center"
      minHeight="100vh"
      sx={{ backgroundColor: "background.default" }}
    >
      <Paper elevation={3} sx={{ p: 4, width: 360 }}>
        <Typography variant="h5" gutterBottom>
          Sales Management
        </Typography>
        <Typography variant="body2" color="text.secondary" gutterBottom>
          Admin sign in
        </Typography>
        <Box component="form" onSubmit={handleSubmit(onSubmit)} sx={{ mt: 2 }}>
          {errorMessage && (
            <Alert severity="error" sx={{ mb: 2 }}>
              {errorMessage}
            </Alert>
          )}
          <TextField
            label="Username"
            fullWidth
            margin="normal"
            autoFocus
            error={Boolean(errors.username)}
            {...register("username", { required: "Username is required" })}
          />
          <TextField
            label="Password"
            type="password"
            fullWidth
            margin="normal"
            error={Boolean(errors.password)}
            {...register("password", { required: "Password is required" })}
          />
          <Button type="submit" fullWidth variant="contained" size="large" sx={{ mt: 3 }} disabled={isSubmitting}>
            {isSubmitting ? "Signing in…" : "Sign in"}
          </Button>
        </Box>
      </Paper>
    </Box>
  );
}
