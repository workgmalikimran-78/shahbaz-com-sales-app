import { useMemo } from "react";
import { Modal, StyleSheet, Text, View } from "react-native";
import { radius, spacing, useAppTheme, type AppColors, type AppTypography } from "../theme";
import { DangerButton, PrimaryButton, SecondaryButton } from "./Button";

interface ConfirmationDialogProps {
  visible: boolean;
  title: string;
  message?: string;
  confirmLabel?: string;
  cancelLabel?: string;
  destructive?: boolean;
  loading?: boolean;
  onConfirm: () => void;
  onCancel: () => void;
}

/**
 * Styled replacement for a native Alert.alert confirmation - used where the spec calls for a
 * richer confirm step (e.g. posting a sale). Plain Alert.alert is left untouched everywhere it's
 * only reporting a result (success/error toasts), per the plan's "logic unchanged" rule.
 */
export function ConfirmationDialog({
  visible,
  title,
  message,
  confirmLabel = "Confirm",
  cancelLabel = "Cancel",
  destructive = false,
  loading = false,
  onConfirm,
  onCancel,
}: ConfirmationDialogProps) {
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);

  return (
    <Modal visible={visible} transparent animationType="fade" onRequestClose={onCancel}>
      <View style={styles.overlay}>
        <View style={styles.sheet}>
          <Text style={typography.cardTitle}>{title}</Text>
          {message && <Text style={[typography.bodyMuted, styles.message]}>{message}</Text>}
          <View style={styles.actions}>
            <View style={styles.actionSlot}>
              <SecondaryButton label={cancelLabel} onPress={onCancel} fullWidth />
            </View>
            <View style={styles.actionSlot}>
              {destructive ? (
                <DangerButton label={confirmLabel} onPress={onConfirm} loading={loading} fullWidth />
              ) : (
                <PrimaryButton label={confirmLabel} onPress={onConfirm} loading={loading} fullWidth />
              )}
            </View>
          </View>
        </View>
      </View>
    </Modal>
  );
}

const makeStyles = (colors: AppColors, _typography: AppTypography) =>
  StyleSheet.create({
    overlay: { flex: 1, backgroundColor: colors.overlay, justifyContent: "flex-end" },
    sheet: {
      backgroundColor: colors.surface,
      borderTopLeftRadius: radius.lg,
      borderTopRightRadius: radius.lg,
      padding: spacing.xl,
      paddingBottom: spacing.xxl,
    },
    message: { marginTop: spacing.xs, marginBottom: spacing.lg },
    actions: { flexDirection: "row", gap: spacing.md, marginTop: spacing.md },
    actionSlot: { flex: 1 },
  });
