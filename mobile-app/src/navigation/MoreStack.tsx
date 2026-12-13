import { createNativeStackNavigator } from "@react-navigation/native-stack";
import { MoreScreen } from "../screens/MoreScreen";
import { CustomersScreen } from "../screens/CustomersScreen";
import { ProductsScreen } from "../screens/ProductsScreen";
import { HistoryScreen } from "../screens/HistoryScreen";
import { ProfileScreen } from "../screens/ProfileScreen";
import { useAppTheme } from "../theme";

export type MoreStackParamList = {
  MoreMenu: undefined;
  Customers: undefined;
  Products: undefined;
  History: undefined;
  Profile: undefined;
};

const Stack = createNativeStackNavigator<MoreStackParamList>();

/**
 * Groups the less-frequently-used screens (Customers, Products, History, Profile) behind the
 * bottom bar's "More" tab, keeping the primary tab bar at 4 items (Dashboard, Invoice, Payments,
 * More) - Invoice and Payments now have their own inline customer/product search, so browsing
 * the full Customers/Products catalogs is no longer a step in the day-to-day sales flow.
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
      <Stack.Screen name="Customers" component={CustomersScreen} options={{ title: "Customers" }} />
      <Stack.Screen name="Products" component={ProductsScreen} options={{ title: "Products" }} />
      <Stack.Screen name="History" component={HistoryScreen} options={{ title: "History" }} />
      <Stack.Screen name="Profile" component={ProfileScreen} options={{ title: "Profile" }} />
    </Stack.Navigator>
  );
}
