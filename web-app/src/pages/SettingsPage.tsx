import { useEffect, useRef, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Alert, Box, Button, Stack, TextField, Typography } from "@mui/material";
import { useForm } from "react-hook-form";
import { getCompanySettings, updateCompanySettings, type UpdateCompanySettingsRequest } from "../api/settings";
import { extractErrorMessage } from "../api/client";

const MAX_LOGO_BYTES = 1_500_000;
const ALLOWED_LOGO_TYPES = new Set(["image/png", "image/jpeg"]);

function readFileAsDataUrl(file: File): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(reader.result as string);
    reader.onerror = () => reject(reader.error);
    reader.readAsDataURL(file);
  });
}

export function SettingsPage() {
  const queryClient = useQueryClient();
  const [successMessage, setSuccessMessage] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const fileInputRef = useRef<HTMLInputElement | null>(null);

  const { data, isLoading } = useQuery({ queryKey: ["settings"], queryFn: getCompanySettings });
  const { register, handleSubmit, reset, watch, setValue, formState } = useForm<UpdateCompanySettingsRequest>();
  const logoDataUri = watch("logoDataUri");

  useEffect(() => {
    if (data) {
      reset({
        companyName: data.companyName,
        headOfficeAddress: data.headOfficeAddress ?? "",
        factoryAddress: data.factoryAddress ?? "",
        taxRegistrationNo: data.taxRegistrationNo ?? "",
        defaultCurrency: data.defaultCurrency,
        invoicePrefix: data.invoicePrefix,
        logoDataUri: data.logoDataUri ?? "",
        adminNotificationEmail: data.adminNotificationEmail ?? "",
      });
    }
  }, [data, reset]);

  const mutation = useMutation({
    mutationFn: updateCompanySettings,
    onSuccess: (updated) => {
      queryClient.setQueryData(["settings"], updated);
      setSuccessMessage("Settings saved.");
      setErrorMessage(null);
    },
    onError: (error) => {
      setErrorMessage(extractErrorMessage(error));
      setSuccessMessage(null);
    },
  });

  async function handleLogoChange(event: React.ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file) {
      return;
    }
    if (!ALLOWED_LOGO_TYPES.has(file.type)) {
      setErrorMessage("Logo must be a PNG or JPEG image.");
      return;
    }
    if (file.size > MAX_LOGO_BYTES) {
      setErrorMessage("Logo is too large — please use an image under 1.5MB.");
      return;
    }
    setErrorMessage(null);
    const dataUri = await readFileAsDataUrl(file);
    setValue("logoDataUri", dataUri, { shouldDirty: true });
  }

  function handleRemoveLogo() {
    setValue("logoDataUri", "", { shouldDirty: true });
  }

  if (isLoading || !data) {
    return <Typography>Loading…</Typography>;
  }

  return (
    <Box sx={{ maxWidth: 560 }}>
      <Typography variant="h5" sx={{ mb: 1 }}>
        Company Settings
      </Typography>
      <Typography variant="body2" color="text.secondary" sx={{ mb: 3 }}>
        This is used as the header on generated invoice PDFs and receipts, and for the invoice number prefix on
        new invoices.
      </Typography>
      {successMessage && (
        <Alert severity="success" sx={{ mb: 2 }} onClose={() => setSuccessMessage(null)}>
          {successMessage}
        </Alert>
      )}
      {errorMessage && (
        <Alert severity="error" sx={{ mb: 2 }} onClose={() => setErrorMessage(null)}>
          {errorMessage}
        </Alert>
      )}
      <Box
        component="form"
        onSubmit={handleSubmit((values) =>
          mutation.mutate({
            ...values,
            logoDataUri: values.logoDataUri || undefined,
            adminNotificationEmail: values.adminNotificationEmail || undefined,
          }),
        )}
      >
        <Stack spacing={2}>
          <TextField
            label="Company Name"
            required
            fullWidth
            {...register("companyName", { required: true })}
          />
          <TextField
            label="Head Office Address"
            fullWidth
            multiline
            rows={2}
            helperText="Shown on invoices as the company's main trading address"
            {...register("headOfficeAddress")}
          />
          <TextField
            label="Factory Address"
            fullWidth
            multiline
            rows={2}
            helperText="Shown on invoices separately from the head office address"
            {...register("factoryAddress")}
          />
          <TextField label="Tax Registration No." fullWidth {...register("taxRegistrationNo")} />
          <TextField
            label="Default Currency"
            required
            fullWidth
            helperText="Shown as a prefix on currency figures across the app, e.g. PKR 1,234.00"
            {...register("defaultCurrency", { required: true })}
          />
          <TextField
            label="Invoice Prefix"
            required
            fullWidth
            helperText="Prepended to new invoice numbers, e.g. ZI-INV-000005"
            {...register("invoicePrefix", { required: true })}
          />

          <Box>
            <Typography variant="body2" sx={{ mb: 1 }}>
              Company Logo
            </Typography>
            <Stack direction="row" spacing={2} alignItems="center">
              <Box
                sx={{
                  width: 96,
                  height: 96,
                  borderRadius: 1,
                  border: "1px dashed",
                  borderColor: "divider",
                  display: "flex",
                  alignItems: "center",
                  justifyContent: "center",
                  overflow: "hidden",
                  bgcolor: "background.default",
                }}
              >
                {logoDataUri ? (
                  <Box component="img" src={logoDataUri} alt="Company logo" sx={{ maxWidth: "100%", maxHeight: "100%" }} />
                ) : (
                  <Typography variant="caption" color="text.secondary">
                    No logo
                  </Typography>
                )}
              </Box>
              <Stack spacing={1}>
                <Button variant="outlined" size="small" onClick={() => fileInputRef.current?.click()}>
                  {logoDataUri ? "Change logo" : "Upload logo"}
                </Button>
                {logoDataUri && (
                  <Button variant="text" size="small" color="error" onClick={handleRemoveLogo}>
                    Remove logo
                  </Button>
                )}
              </Stack>
              <input
                ref={fileInputRef}
                type="file"
                accept="image/png,image/jpeg"
                hidden
                onChange={handleLogoChange}
              />
            </Stack>
            <Typography variant="caption" color="text.secondary">
              PNG or JPEG, up to 1.5MB.
            </Typography>
          </Box>

          <TextField
            label="Admin Notification Email"
            type="email"
            fullWidth
            helperText="Gets a copy whenever someone sends an invoice email to a customer from the Invoices page."
            {...register("adminNotificationEmail")}
          />

          <Button type="submit" variant="contained" disabled={formState.isSubmitting || mutation.isPending}>
            Save
          </Button>
        </Stack>
      </Box>
    </Box>
  );
}
