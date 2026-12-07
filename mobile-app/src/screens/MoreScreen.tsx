import { useMemo, useState } from "react";
import { StyleSheet, Text, TouchableOpacity, View } from "react-native";
import { Ionicons } from "@expo/vector-icons";
import { useNavigation } from "@react-navigation/native";
import type { NativeStackNavigationProp } from "@react-navigation/native-stack";
import { useAuth } from "../auth/AuthContext";
import { Card } from "../components/Card";
import { ConfirmationDialog } from "../components/ConfirmationDialog";
import type { MoreStackParamList } from "../navigation/MoreStack";
import { spacing, useAppTheme, type AppColors, type AppTypography } from "../theme";

type Nav = NativeStackNavigationProp<MoreStackParamList, "MoreMenu">;

export function MoreScreen() {
  const navigation = useNavigation<Nav>();
  const { logout } = useAuth();
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);
  const [confirmingLogout, setConfirmingLogout] = useState(false);
  const [isLoggingOut, setIsLoggingOut] = useState(false);

  async function handleLogout() {
    setIsLoggingOut(true);
    try {
      await logout();
    } finally {
      setIsLoggingOut(false);
      setConfirmingLogout(false);
    }
  }

  return (
    <View style={styles.container}>
      <Card style={styles.card}>
        <MenuRow icon="cash-outline" label="Payments" onPress={() => navigation.navigate("Payments")} />
        <MenuRow icon="time-outline" label="History" onPress={() => navigation.navigate("History")} />
        <MenuRow icon="person-circle-outline" label="Profile" onPress={() => navigation.navigate("Profile")} />
        <MenuRow icon="log-out-outline" label="Log Out" tone="danger" onPress={() => setConfirmingLogout(true)} last />
      </Card>

      <ConfirmationDialog
        visible={confirmingLogout}
        title="Log out?"
        message="You'll need to sign in again to access your sales, customers, and payments."
        confirmLabel="Log Out"
        destructive
        loading={isLoggingOut}
        onConfirm={handleLogout}
        onCancel={() => setConfirmingLogout(false)}
      />
    </View>
  );
}

function MenuRow({
  icon,
  label,
  onPress,
  tone = "default",
  last,
}: {
  icon: keyof typeof Ionicons.glyphMap;
  label: string;
  onPress: () => void;
  tone?: "default" | "danger";
  last?: boolean;
}) {
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);
  const color = tone === "danger" ? colors.error : colors.textPrimary;
  return (
    <TouchableOpacity style={[styles.row, last && styles.rowLast]} onPress={onPress} activeOpacity={0.7}>
      <Ionicons name={icon} size={20} color={tone === "danger" ? colors.error : colors.primary} />
      <Text style={[typography.body, styles.rowLabel, { color }]}>{label}</Text>
      {tone !== "danger" && <Ionicons name="chevron-forward" size={18} color={colors.textSecondary} />}
    </TouchableOpacity>
  );
}

const makeStyles = (colors: AppColors, typography: AppTypography) => StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background, padding: spacing.lg },
  card: { padding: 0, overflow: "hidden" },
  row: {
    flexDirection: "row",
    alignItems: "center",
    paddingVertical: spacing.lg,
    paddingHorizontal: spacing.lg,
    borderBottomWidth: 1,
    borderBottomColor: colors.border,
    gap: spacing.md,
  },
  rowLast: { borderBottomWidth: 0 },
  rowLabel: { flex: 1 },
});
