import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from "react";
import { useColorScheme } from "react-native";
import { darkColors, lightColors, type AppColors } from "./colors";
import { createTypography, type AppTypography } from "./typography";
import { radius, shadow, spacing } from "./spacing";
import { themeStorage } from "./themeStorage";

export type ThemePreference = "light" | "dark" | "system";
export type ThemeMode = "light" | "dark";

interface ThemeContextValue {
  preference: ThemePreference;
  setPreference: (preference: ThemePreference) => void;
  mode: ThemeMode;
  colors: AppColors;
  typography: AppTypography;
  spacing: typeof spacing;
  radius: typeof radius;
  shadow: typeof shadow;
}

const ThemeContext = createContext<ThemeContextValue | undefined>(undefined);

function isThemePreference(value: string | null): value is ThemePreference {
  return value === "light" || value === "dark" || value === "system";
}

export function ThemeProvider({ children }: { children: ReactNode }) {
  const systemScheme = useColorScheme();
  const [preference, setPreferenceState] = useState<ThemePreference>("system");

  useEffect(() => {
    themeStorage.getPreference().then((stored) => {
      if (isThemePreference(stored)) {
        setPreferenceState(stored);
      }
    });
  }, []);

  function setPreference(next: ThemePreference) {
    setPreferenceState(next);
    themeStorage.setPreference(next).catch(() => undefined);
  }

  // Avoids a flash of the wrong theme between first paint and the async storage read
  // resolving - render nothing meaningful changes visually either way since this only gates
  // a brief instant, but keeps the resolved mode consistent once it does.
  const mode: ThemeMode = preference === "system" ? (systemScheme === "dark" ? "dark" : "light") : preference;
  const colors = mode === "dark" ? darkColors : lightColors;
  const typography = useMemo(() => createTypography(colors), [colors]);

  const value = useMemo<ThemeContextValue>(
    () => ({ preference, setPreference, mode, colors, typography, spacing, radius, shadow }),
    [preference, mode, colors, typography],
  );

  return <ThemeContext.Provider value={value}>{children}</ThemeContext.Provider>;
}

export function useAppTheme(): ThemeContextValue {
  const context = useContext(ThemeContext);
  if (!context) {
    throw new Error("useAppTheme must be used within a ThemeProvider");
  }
  return context;
}
