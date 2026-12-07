import { useMemo } from "react";
import { Ionicons } from "@expo/vector-icons";
import { StyleSheet, Text, View } from "react-native";
import { spacing, useAppTheme, type AppColors, type AppTypography } from "../theme";

interface EmptyStateProps {
  icon?: keyof typeof Ionicons.glyphMap;
  title: string;
  message?: string;
}

export function EmptyState({ icon = "file-tray-outline", title, message }: EmptyStateProps) {
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);
  return (
    <View style={styles.container}>
      <Ionicons name={icon} size={40} color={colors.borderStrong} />
      <Text style={styles.title}>{title}</Text>
      {message && <Text style={styles.message}>{message}</Text>}
    </View>
  );
}

const makeStyles = (colors: AppColors, typography: AppTypography) =>
  StyleSheet.create({
    container: { alignItems: "center", justifyContent: "center", paddingVertical: spacing.xxxl, paddingHorizontal: spacing.xl },
    title: { ...typography.cardTitle, color: colors.textSecondary, marginTop: spacing.md, textAlign: "center" },
    message: { ...typography.caption, marginTop: spacing.xs, textAlign: "center" },
  });
