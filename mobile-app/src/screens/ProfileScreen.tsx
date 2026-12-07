import { useMemo, useState } from "react";
import { ScrollView, StyleSheet, Text, View } from "react-native";
import { Ionicons } from "@expo/vector-icons";
import { useAuth } from "../auth/AuthContext";
import { Card } from "../components/Card";
import { Chip } from "../components/Chip";
import { DangerButton } from "../components/Button";
import { ConfirmationDialog } from "../components/ConfirmationDialog";
import { radius, spacing, useAppTheme, type AppColors, type AppTypography, type ThemePreference } from "../theme";

const APPEARANCE_OPTIONS: { value: ThemePreference; label: string }[] = [
  { value: "light", label: "Light" },
  { value: "dark", label: "Dark" },
  { value: "system", label: "System" },
];

export function ProfileScreen() {
  const { user, logout } = useAuth();
  const { colors, typography, preference, setPreference } = useAppTheme();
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
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      <Card style={styles.profileCard}>
        <View style={styles.avatar}>
          <Text style={styles.avatarText}>{(user?.fullName ?? "?").slice(0, 1).toUpperCase()}</Text>
        </View>
        <Text style={typography.cardTitle}>{user?.fullName}</Text>
        <Text style={typography.bodyMuted}>@{user?.username}</Text>
        <View style={styles.roleRow}>
          {(user?.roles ?? []).map((role) => (
            <View key={role} style={styles.rolePill}>
              <Text style={styles.roleText}>{role}</Text>
            </View>
          ))}
        </View>
      </Card>

      <Text style={styles.sectionHeading}>Account</Text>
      <Card style={styles.infoCard}>
        <InfoRow icon="mail-outline" label="Email" value={user?.email ?? "—"} />
        <InfoRow icon="shield-checkmark-outline" label="Status" value={user?.status ?? "—"} last />
      </Card>

      <Text style={styles.sectionHeading}>Appearance</Text>
      <Card style={styles.appearanceCard}>
        <View style={styles.appearanceRow}>
          {APPEARANCE_OPTIONS.map((option) => (
            <Chip
              key={option.value}
              label={option.label}
              active={preference === option.value}
              onPress={() => setPreference(option.value)}
            />
          ))}
        </View>
      </Card>

      <DangerButton
        label="Log Out"
        onPress={() => setConfirmingLogout(true)}
        icon={<Ionicons name="log-out-outline" size={18} color={colors.error} style={styles.logoutIcon} />}
        fullWidth
      />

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
    </ScrollView>
  );
}

function InfoRow({ icon, label, value, last }: { icon: keyof typeof Ionicons.glyphMap; label: string; value: string; last?: boolean }) {
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);
  return (
    <View style={[styles.infoRow, last && styles.infoRowLast]}>
      <Ionicons name={icon} size={18} color={colors.textSecondary} />
      <Text style={[typography.body, styles.infoLabel]}>{label}</Text>
      <Text style={typography.bodyMuted}>{value}</Text>
    </View>
  );
}

const makeStyles = (colors: AppColors, typography: AppTypography) => StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  content: { padding: spacing.lg },
  profileCard: { alignItems: "center", marginBottom: spacing.lg },
  avatar: {
    width: 64,
    height: 64,
    borderRadius: radius.pill,
    backgroundColor: colors.primary,
    alignItems: "center",
    justifyContent: "center",
    marginBottom: spacing.md,
  },
  avatarText: { color: colors.textInverse, fontSize: 26, fontWeight: "700" },
  roleRow: { flexDirection: "row", gap: spacing.xs, marginTop: spacing.sm },
  rolePill: { backgroundColor: colors.secondaryLight, borderRadius: radius.pill, paddingHorizontal: spacing.sm, paddingVertical: 3 },
  roleText: { color: colors.secondary, fontSize: 11, fontWeight: "700" },
  sectionHeading: { ...typography.sectionTitle, marginBottom: spacing.sm },
  infoCard: { marginBottom: spacing.xl, padding: spacing.md },
  infoRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: spacing.sm,
    paddingVertical: spacing.sm,
    borderBottomWidth: 1,
    borderBottomColor: colors.border,
  },
  infoRowLast: { borderBottomWidth: 0 },
  infoLabel: { flex: 1 },
  appearanceCard: { marginBottom: spacing.xl, padding: spacing.md },
  appearanceRow: { flexDirection: "row" },
  logoutIcon: { marginRight: spacing.xs },
});
