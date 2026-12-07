import { useMemo, type ReactNode } from "react";
import { StyleSheet, Text, View } from "react-native";
import { spacing, useAppTheme, type AppColors, type AppTypography } from "../theme";

interface AppHeaderProps {
  title: string;
  subtitle?: string;
  rightAccessory?: ReactNode;
}

/** Consistent in-content header banner (Dashboard welcome section, Profile, etc.). */
export function AppHeader({ title, subtitle, rightAccessory }: AppHeaderProps) {
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);
  return (
    <View style={styles.container}>
      <View style={styles.textGroup}>
        <Text style={typography.screenTitle}>{title}</Text>
        {subtitle && <Text style={[typography.bodyMuted, styles.subtitle]}>{subtitle}</Text>}
      </View>
      {rightAccessory}
    </View>
  );
}

const makeStyles = (colors: AppColors, _typography: AppTypography) =>
  StyleSheet.create({
    container: {
      flexDirection: "row",
      alignItems: "center",
      justifyContent: "space-between",
      backgroundColor: colors.background,
      paddingBottom: spacing.lg,
    },
    textGroup: { flex: 1 },
    subtitle: { marginTop: spacing.xs / 2 },
  });
