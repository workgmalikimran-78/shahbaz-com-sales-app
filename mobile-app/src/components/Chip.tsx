import { useMemo } from "react";
import { StyleSheet, Text, TouchableOpacity } from "react-native";
import { radius, spacing, useAppTheme, type AppColors } from "../theme";

/** The filter-chip pattern duplicated across Products (category/sort) and History (status/method). */
export function Chip({ label, active, onPress }: { label: string; active: boolean; onPress: () => void }) {
  const { colors } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors), [colors]);
  return (
    <TouchableOpacity style={[styles.chip, active && styles.chipActive]} onPress={onPress} activeOpacity={0.75}>
      <Text style={[styles.text, active && styles.textActive]}>{label}</Text>
    </TouchableOpacity>
  );
}

const makeStyles = (colors: AppColors) =>
  StyleSheet.create({
    chip: {
      backgroundColor: colors.surface,
      borderRadius: radius.pill,
      borderWidth: 1,
      borderColor: colors.border,
      paddingHorizontal: spacing.md,
      paddingVertical: spacing.sm - 2,
      marginRight: spacing.sm,
    },
    chipActive: { backgroundColor: colors.primary, borderColor: colors.primary },
    text: { fontSize: 12, fontWeight: "600", color: colors.textSecondary },
    textActive: { color: colors.textInverse },
  });
