import { createTheme, type Theme } from "@mui/material/styles";
import type { PaletteMode } from "@mui/material";

/**
 * Dark and light are two deliberately distinct palettes (not one color set with brightness
 * inverted) - each has its own card-border tint, shadow strength, and slightly different accent
 * shade chosen for contrast on that mode's background, while keeping the same violet/cyan brand
 * identity in both.
 */
export function getAppTheme(mode: PaletteMode): Theme {
  const isDark = mode === "dark";

  return createTheme({
    palette: {
      mode,
      primary: { main: isDark ? "#8B5CF6" : "#7C3AED" },
      secondary: { main: isDark ? "#22D3EE" : "#0891B2" },
      background: {
        default: isDark ? "#0B0E17" : "#F6F5FB",
        paper: isDark ? "#141829" : "#FFFFFF",
      },
      // Dark mode omits `text` entirely so MUI's own (already-good, white-ish) dark defaults
      // apply - passing an explicit `undefined` here instead of omitting the key breaks MUI's
      // palette merge (confirmed live: CssBaseline crashed reading `.primary` off an undefined
      // text palette).
      ...(isDark ? {} : { text: { primary: "#1A2130", secondary: "#5C6679" } }),
      success: { main: isDark ? "#34D399" : "#059669" },
      warning: { main: isDark ? "#FBBF24" : "#D97706" },
      error: { main: isDark ? "#F87171" : "#DC2626" },
    },
    shape: { borderRadius: 14 },
    typography: {
      fontFamily: "'Inter', 'Roboto', 'Helvetica', 'Arial', sans-serif",
    },
    components: {
      MuiCard: {
        styleOverrides: {
          root: {
            border: isDark ? "1px solid rgba(139, 92, 246, 0.15)" : "1px solid rgba(124, 58, 237, 0.12)",
            backgroundImage: "none",
            boxShadow: isDark ? "0 4px 24px rgba(0, 0, 0, 0.3)" : "0 1px 2px rgba(26, 33, 48, 0.04), 0 8px 24px rgba(26, 33, 48, 0.06)",
          },
        },
      },
      MuiPaper: {
        styleOverrides: {
          root: {
            backgroundImage: "none",
          },
        },
      },
    },
  });
}
