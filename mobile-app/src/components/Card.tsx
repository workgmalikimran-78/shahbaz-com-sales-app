import { useMemo, type ReactNode } from "react";
import { StyleSheet, Text, View } from "react-native";
import { radius, shadow, spacing, useAppTheme, type AppColors, type AppTypography } from "../theme";

export function Card({ children, style }: { children: ReactNode; style?: object }) {
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);
  return <View style={[styles.card, style]}>{children}</View>;
}

interface SummaryCardProps {
  label: string;
  value: string;
  subvalue?: string;
  icon?: ReactNode;
  tone?: "default" | "success" | "warning" | "error";
}

/** KPI-style tile for Dashboard - label/value/subvalue + an optional leading icon. */
export function SummaryCard({ label, value, subvalue, icon, tone = "default" }: SummaryCardProps) {
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);

  return (
    <Card style={styles.summaryCard}>
      <View style={styles.summaryHeader}>
        <Text style={typography.sectionTitle}>{label}</Text>
        {icon && <View style={styles.summaryIcon}>{icon}</View>}
      </View>
      <Text style={[typography.financialValueLarge, toneTextStyle(colors, tone)]}>{value}</Text>
      {subvalue && <Text style={typography.bodyMuted}>{subvalue}</Text>}
    </Card>
  );
}

function toneTextStyle(colors: AppColors, tone: SummaryCardProps["tone"]) {
  switch (tone) {
    case "success":
      return { color: colors.success };
    case "warning":
      return { color: colors.warning };
    case "error":
      return { color: colors.error };
    default:
      return undefined;
  }
}

const makeStyles = (colors: AppColors, _typography: AppTypography) =>
  StyleSheet.create({
    card: {
      backgroundColor: colors.surface,
      borderRadius: radius.lg,
      padding: spacing.lg,
      ...shadow.card,
    },
    summaryCard: { flexGrow: 1, flexBasis: "47%", minWidth: 150 },
    summaryHeader: { flexDirection: "row", alignItems: "center", justifyContent: "space-between", marginBottom: spacing.xs },
    summaryIcon: { opacity: 0.8 },
  });
