import { useMemo } from "react";
import { StyleSheet, Text, View } from "react-native";
import { radius, spacing, useAppTheme, type AppColors } from "../theme";

export type BadgeTone = "success" | "warning" | "error" | "info" | "neutral";

/**
 * Generalizes what used to be HistoryScreen's one-off statusStyle() function - every
 * status/stage pill across the app (invoice status, payment status, offline sync stage) now
 * goes through one tone-mapping component instead of each screen inventing its own colors.
 */
export function StatusBadge({ label, tone = "neutral" }: { label: string; tone?: BadgeTone }) {
  const { colors } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors), [colors]);
  const toneStyle = makeToneStyles(colors)[tone];
  return (
    <View style={[styles.badge, { backgroundColor: toneStyle.bg }]}>
      <Text style={[styles.text, { color: toneStyle.color }]}>{label}</Text>
    </View>
  );
}

const makeToneStyles = (colors: AppColors): Record<BadgeTone, { bg: string; color: string }> => ({
  success: { bg: colors.successBg, color: colors.success },
  warning: { bg: colors.warningBg, color: colors.warning },
  error: { bg: colors.errorBg, color: colors.error },
  info: { bg: colors.infoBg, color: colors.info },
  neutral: { bg: colors.neutralBg, color: colors.textSecondary },
});

export function invoiceStatusTone(status: string): BadgeTone {
  switch (status) {
    case "PAID":
      return "success";
    case "VOID":
      return "error";
    case "PARTIALLY_PAID":
      return "warning";
    default:
      return "info";
  }
}

export function syncStageTone(stage: string): BadgeTone {
  switch (stage) {
    case "SYNCED":
      return "success";
    case "FAILED":
      return "error";
    case "DRAFT_SYNCED":
      return "info";
    default:
      return "warning";
  }
}

const makeStyles = (_colors: AppColors) =>
  StyleSheet.create({
    badge: {
      alignSelf: "flex-start",
      borderRadius: radius.pill,
      paddingHorizontal: spacing.sm + 2,
      paddingVertical: 3,
    },
    text: { fontSize: 11, fontWeight: "700" },
  });
