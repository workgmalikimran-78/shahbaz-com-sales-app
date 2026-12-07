import { useMemo, useState } from "react";
import { KeyboardAvoidingView, Platform, StyleSheet, Text, View } from "react-native";
import { Ionicons } from "@expo/vector-icons";
import { useAuth } from "../auth/AuthContext";
import { extractErrorMessage } from "../api/client";
import { AppTextField } from "../components/AppTextField";
import { PrimaryButton } from "../components/Button";
import { radius, spacing, useAppTheme, type AppColors, type AppTypography } from "../theme";

export function LoginScreen() {
  const { login } = useAuth();
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  async function handleSubmit() {
    if (!username.trim() || !password) {
      setErrorMessage("Username and password are required.");
      return;
    }
    setIsSubmitting(true);
    setErrorMessage(null);
    try {
      await login(username.trim(), password);
    } catch (error) {
      setErrorMessage(extractErrorMessage(error));
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <KeyboardAvoidingView
      style={styles.container}
      behavior={Platform.OS === "ios" ? "padding" : undefined}
    >
      <View style={styles.card}>
        <View style={styles.brandMark}>
          <Ionicons name="business" size={28} color={colors.textInverse} />
        </View>
        <Text style={styles.title}>Sales Management</Text>
        <Text style={styles.subtitle}>Salesman sign in</Text>

        {errorMessage && (
          <View style={styles.errorBanner}>
            <Ionicons name="alert-circle" size={16} color={colors.error} />
            <Text style={styles.error}>{errorMessage}</Text>
          </View>
        )}

        <AppTextField
          label="Username"
          placeholder="Enter your username"
          autoCapitalize="none"
          autoCorrect={false}
          value={username}
          onChangeText={setUsername}
        />
        <AppTextField
          label="Password"
          placeholder="Enter your password"
          isPassword
          value={password}
          onChangeText={setPassword}
        />

        <PrimaryButton
          label={isSubmitting ? "Signing in…" : "Sign In"}
          onPress={handleSubmit}
          loading={isSubmitting}
          fullWidth
        />
      </View>
    </KeyboardAvoidingView>
  );
}

const makeStyles = (colors: AppColors, typography: AppTypography) => StyleSheet.create({
  container: {
    flex: 1,
    justifyContent: "center",
    alignItems: "center",
    backgroundColor: colors.background,
    padding: spacing.xl,
  },
  card: {
    width: "100%",
    maxWidth: 380,
    backgroundColor: colors.surface,
    borderRadius: radius.lg,
    padding: spacing.xxl,
  },
  brandMark: {
    width: 56,
    height: 56,
    borderRadius: radius.md,
    backgroundColor: colors.primary,
    alignItems: "center",
    justifyContent: "center",
    marginBottom: spacing.lg,
  },
  title: { ...typography.screenTitle, marginBottom: 4 },
  subtitle: { ...typography.bodyMuted, marginBottom: spacing.xl },
  errorBanner: {
    flexDirection: "row",
    alignItems: "center",
    gap: spacing.xs,
    backgroundColor: colors.errorBg,
    borderRadius: radius.sm,
    padding: spacing.sm,
    marginBottom: spacing.md,
  },
  error: { color: colors.error, fontSize: 13, flexShrink: 1 },
});
