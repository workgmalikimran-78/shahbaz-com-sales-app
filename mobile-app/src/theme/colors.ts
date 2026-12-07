/**
 * Two full palettes (light/dark), same keys in both - the one place colors are configured.
 * Screens/components never import these directly; they go through useAppTheme() in
 * ThemeContext.tsx so a mode switch actually repaints already-rendered screens.
 */
export interface AppColors {
  primary: string;
  primaryDark: string;
  secondary: string;
  secondaryLight: string;
  background: string;
  surface: string;
  surfaceAlt: string;
  textPrimary: string;
  textSecondary: string;
  textInverse: string;
  placeholder: string;
  success: string;
  successBg: string;
  warning: string;
  warningBg: string;
  error: string;
  errorBg: string;
  info: string;
  infoBg: string;
  neutral: string;
  neutralBg: string;
  border: string;
  borderStrong: string;
  disabled: string;
  overlay: string;
  skeleton: string;
}

export const lightColors: AppColors = {
  primary: "#173B63",
  primaryDark: "#102A49",
  secondary: "#2563EB",
  secondaryLight: "#DBEAFE",

  background: "#F5F7FA",
  surface: "#FFFFFF",
  surfaceAlt: "#F1F5F9",

  textPrimary: "#172B4D",
  textSecondary: "#64748B",
  textInverse: "#FFFFFF",
  placeholder: "#94A3B8",

  success: "#16A34A",
  successBg: "#DCFCE7",
  warning: "#F59E0B",
  warningBg: "#FEF3C7",
  error: "#DC2626",
  errorBg: "#FEE2E2",
  info: "#2563EB",
  infoBg: "#DBEAFE",
  neutral: "#64748B",
  neutralBg: "#E2E8F0",

  border: "#E2E8F0",
  borderStrong: "#CBD5E1",
  disabled: "#CBD5E1",
  overlay: "rgba(23, 43, 77, 0.45)",
  skeleton: "#E2E8F0",
};

export const darkColors: AppColors = {
  primary: "#3B82F6",
  primaryDark: "#2563EB",
  secondary: "#60A5FA",
  secondaryLight: "#1E3A5F",

  background: "#0B1220",
  surface: "#141B2D",
  surfaceAlt: "#1C2436",

  textPrimary: "#E2E8F0",
  textSecondary: "#94A3B8",
  textInverse: "#F8FAFC",
  placeholder: "#64748B",

  success: "#22C55E",
  successBg: "#143322",
  warning: "#FBBF24",
  warningBg: "#3A2A10",
  error: "#F87171",
  errorBg: "#3A1518",
  info: "#60A5FA",
  infoBg: "#1E2A42",
  neutral: "#94A3B8",
  neutralBg: "#1F2937",

  border: "#26324A",
  borderStrong: "#39475F",
  disabled: "#39475F",
  overlay: "rgba(0, 0, 0, 0.6)",
  skeleton: "#1F2937",
};
