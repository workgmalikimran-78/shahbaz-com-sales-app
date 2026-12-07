import { useMemo, type ReactNode } from "react";
import { StyleSheet, TextInput, View } from "react-native";
import { Ionicons } from "@expo/vector-icons";
import { radius, spacing, useAppTheme, type AppColors } from "../theme";

interface SearchFieldProps {
  value: string;
  onChangeText: (value: string) => void;
  placeholder?: string;
  rightAccessory?: ReactNode;
}

/** The search-box-with-icon pattern that was duplicated across Customers/Products/History. */
export function SearchField({ value, onChangeText, placeholder = "Search", rightAccessory }: SearchFieldProps) {
  const { colors } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors), [colors]);

  return (
    <View style={styles.row}>
      <View style={styles.inputWrapper}>
        <Ionicons name="search-outline" size={18} color={colors.textSecondary} style={styles.icon} />
        <TextInput
          style={styles.input}
          placeholder={placeholder}
          placeholderTextColor={colors.placeholder}
          value={value}
          onChangeText={onChangeText}
        />
      </View>
      {rightAccessory}
    </View>
  );
}

const makeStyles = (colors: AppColors) =>
  StyleSheet.create({
    row: { flexDirection: "row", alignItems: "center", gap: spacing.sm, marginBottom: spacing.md },
    inputWrapper: {
      flex: 1,
      flexDirection: "row",
      alignItems: "center",
      backgroundColor: colors.surface,
      borderRadius: radius.md,
      borderWidth: 1,
      borderColor: colors.border,
      paddingHorizontal: spacing.md,
    },
    icon: { marginRight: spacing.xs },
    input: { flex: 1, paddingVertical: spacing.md, fontSize: 15, color: colors.textPrimary },
  });
