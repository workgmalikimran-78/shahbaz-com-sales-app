import { useMemo, type ReactNode } from "react";
import { ActivityIndicator, StyleSheet, Text, TouchableOpacity, type GestureResponderEvent } from "react-native";
import { radius, spacing, useAppTheme, type AppColors, type AppTypography } from "../theme";

type ButtonVariant = "primary" | "secondary" | "danger";

interface ButtonProps {
  label: string;
  onPress: (event: GestureResponderEvent) => void;
  variant?: ButtonVariant;
  loading?: boolean;
  disabled?: boolean;
  icon?: ReactNode;
  fullWidth?: boolean;
}

/**
 * Single Button with a `variant` prop rather than three separate components under the hood -
 * PrimaryButton/SecondaryButton/DangerButton below are thin named wrappers so call sites read
 * the way the design system doc names them, without duplicating the style logic three times.
 */
export function Button({ label, onPress, variant = "primary", loading = false, disabled = false, icon, fullWidth }: ButtonProps) {
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);
  const variantStyles = useMemo(() => makeVariantStyles(colors), [colors]);
  const isDisabled = disabled || loading;

  return (
    <TouchableOpacity
      style={[
        styles.base,
        variantStyles[variant].container,
        fullWidth && styles.fullWidth,
        isDisabled && styles.disabled,
      ]}
      onPress={onPress}
      disabled={isDisabled}
      activeOpacity={0.75}
    >
      {loading ? (
        <ActivityIndicator color={variantStyles[variant].text.color} size="small" />
      ) : (
        <>
          {icon}
          <Text style={[typography.button, variantStyles[variant].text, icon ? styles.labelWithIcon : null]}>
            {label}
          </Text>
        </>
      )}
    </TouchableOpacity>
  );
}

export function PrimaryButton(props: Omit<ButtonProps, "variant">) {
  return <Button {...props} variant="primary" />;
}

export function SecondaryButton(props: Omit<ButtonProps, "variant">) {
  return <Button {...props} variant="secondary" />;
}

export function DangerButton(props: Omit<ButtonProps, "variant">) {
  return <Button {...props} variant="danger" />;
}

const makeStyles = (_colors: AppColors, _typography: AppTypography) =>
  StyleSheet.create({
    base: {
      flexDirection: "row",
      alignItems: "center",
      justifyContent: "center",
      borderRadius: radius.md,
      paddingVertical: spacing.md,
      paddingHorizontal: spacing.lg,
    },
    fullWidth: { width: "100%" },
    disabled: { opacity: 0.5 },
    labelWithIcon: { marginLeft: spacing.xs },
  });

const makeVariantStyles = (colors: AppColors): Record<ButtonVariant, { container: object; text: { color: string } }> => ({
  primary: {
    container: { backgroundColor: colors.primary },
    text: { color: colors.textInverse },
  },
  secondary: {
    container: { backgroundColor: colors.surface, borderWidth: 1, borderColor: colors.border },
    text: { color: colors.primary },
  },
  danger: {
    container: { backgroundColor: colors.surface, borderWidth: 1, borderColor: colors.error },
    text: { color: colors.error },
  },
});
