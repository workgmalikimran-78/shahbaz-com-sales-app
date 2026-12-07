import { createNativeStackNavigator } from "@react-navigation/native-stack";
import { MoreScreen } from "../screens/MoreScreen";
import { PaymentsScreen } from "../screens/PaymentsScreen";
import { HistoryScreen } from "../screens/HistoryScreen";
import { ProfileScreen } from "../screens/ProfileScreen";
import { useAppTheme } from "../theme";

export type MoreStackParamList = {
  MoreMenu: undefined;
  Payments: undefined;
  History: undefined;
  Profile: undefined;
};

const Stack = createNativeStackNavigator<MoreStackParamList>();

/**
 * Groups the less-frequently-used screens (Payments, History, Profile) behind the bottom bar's
 * "More" tab, keeping the primary tab bar at 5 items instead of 7 - standard mobile nav
 * guidance, and what the spec's own suggested pattern implies.
 */
export function MoreStack() {
  const { colors } = useAppTheme();
  return (
    <Stack.Navigator
      screenOptions={{
        headerStyle: { backgroundColor: colors.surface },
        headerTitleStyle: { color: colors.textPrimary },
        headerTintColor: colors.primary,
      }}
    >
      <Stack.Screen name="MoreMenu" component={MoreScreen} options={{ title: "More" }} />
      <Stack.Screen name="Payments" component={PaymentsScreen} options={{ title: "Payments" }} />
      <Stack.Screen name="History" component={HistoryScreen} options={{ title: "History" }} />
      <Stack.Screen name="Profile" component={ProfileScreen} options={{ title: "Profile" }} />
    </Stack.Navigator>
  );
}
