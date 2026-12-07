import { Platform } from "react-native";
import type { AppColors } from "./colors";

/**
 * Inter isn't bundled (would need a font-loading dependency + async load gate) - the platform
 * system font is the "closest available platform-compatible alternative" the spec allows for.
 */
const fontFamily = Platform.select({ ios: "System", android: "sans-serif", default: "System" });

/** A function of the active palette, since every entry bakes in a text color. */
export function createTypography(colors: AppColors) {
  return {
    screenTitle: { fontFamily, fontSize: 24, fontWeight: "700" as const, color: colors.textPrimary },
    sectionTitle: {
      fontFamily,
      fontSize: 13,
      fontWeight: "700" as const,
      color: colors.textSecondary,
      textTransform: "uppercase" as const,
      letterSpacing: 0.6,
    },
    cardTitle: { fontFamily, fontSize: 16, fontWeight: "600" as const, color: colors.textPrimary },
    body: { fontFamily, fontSize: 14, fontWeight: "400" as const, color: colors.textPrimary },
    bodyMuted: { fontFamily, fontSize: 14, fontWeight: "400" as const, color: colors.textSecondary },
    label: { fontFamily, fontSize: 13, fontWeight: "500" as const, color: colors.textSecondary },
    caption: { fontFamily, fontSize: 12, fontWeight: "400" as const, color: colors.textSecondary },
    financialValue: { fontFamily, fontSize: 20, fontWeight: "700" as const, color: colors.textPrimary },
    financialValueLarge: { fontFamily, fontSize: 28, fontWeight: "700" as const, color: colors.textPrimary },
    button: { fontFamily, fontSize: 15, fontWeight: "600" as const },
  } as const;
}

export type AppTypography = ReturnType<typeof createTypography>;
