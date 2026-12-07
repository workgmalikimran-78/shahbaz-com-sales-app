import { useMemo, useState } from "react";
import { StyleSheet, Text, TextInput, TouchableOpacity, View, type TextInputProps } from "react-native";
import { Ionicons } from "@expo/vector-icons";
import { radius, spacing, useAppTheme, type AppColors, type AppTypography } from "../theme";

interface AppTextFieldProps extends TextInputProps {
  label?: string;
  error?: string | null;
  isPassword?: boolean;
}

/** Labeled text input with error state and an optional password-visibility toggle. */
export function AppTextField({ label, error, isPassword, style, ...inputProps }: AppTextFieldProps) {
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);
  const [isSecure, setIsSecure] = useState(Boolean(isPassword));

  return (
    <View style={styles.container}>
      {label && <Text style={styles.label}>{label}</Text>}
      <View style={[styles.inputWrapper, error && styles.inputWrapperError]}>
        <TextInput
          style={[styles.input, style]}
          placeholderTextColor={colors.placeholder}
          secureTextEntry={isPassword ? isSecure : inputProps.secureTextEntry}
          {...inputProps}
        />
        {isPassword && (
          <TouchableOpacity
            onPress={() => setIsSecure((value) => !value)}
            style={styles.toggle}
            accessibilityLabel={isSecure ? "Show password" : "Hide password"}
          >
            <Ionicons name={isSecure ? "eye-outline" : "eye-off-outline"} size={20} color={colors.textSecondary} />
          </TouchableOpacity>
        )}
      </View>
      {error && <Text style={styles.error}>{error}</Text>}
    </View>
  );
}

const makeStyles = (colors: AppColors, typography: AppTypography) =>
  StyleSheet.create({
    container: { marginBottom: spacing.md },
    label: { ...typography.label, marginBottom: spacing.xs },
    inputWrapper: {
      flexDirection: "row",
      alignItems: "center",
      backgroundColor: colors.surface,
      borderWidth: 1,
      borderColor: colors.border,
      borderRadius: radius.md,
    },
    inputWrapperError: { borderColor: colors.error },
    input: {
      flex: 1,
      paddingHorizontal: spacing.md,
      paddingVertical: spacing.md,
      fontSize: 16,
      color: colors.textPrimary,
    },
    toggle: { paddingHorizontal: spacing.md },
    error: { ...typography.caption, color: colors.error, marginTop: spacing.xs },
  });
