import { Ionicons } from "@expo/vector-icons";
import { createBottomTabNavigator } from "@react-navigation/bottom-tabs";
import type { NavigatorScreenParams } from "@react-navigation/native";
import { DashboardScreen } from "../screens/DashboardScreen";
import { CustomersScreen } from "../screens/CustomersScreen";
import { ProductsScreen } from "../screens/ProductsScreen";
import { CartScreen } from "../screens/CartScreen";
import { MoreStack, type MoreStackParamList } from "./MoreStack";
import { useAppTheme } from "../theme";

export type MainTabParamList = {
  Dashboard: undefined;
  Customers: undefined;
  Products: undefined;
  Cart: undefined;
  More: NavigatorScreenParams<MoreStackParamList> | undefined;
};

type IconName = keyof typeof Ionicons.glyphMap;

const TAB_ICONS: Record<keyof MainTabParamList, IconName> = {
  Dashboard: "grid-outline",
  Customers: "people-outline",
  Products: "cube-outline",
  Cart: "cart-outline",
  More: "menu-outline",
};

const Tab = createBottomTabNavigator<MainTabParamList>();

export function MainTabs() {
  const { colors } = useAppTheme();
  return (
    <Tab.Navigator
      screenOptions={({ route }) => ({
        headerTitleAlign: "center",
        headerStyle: { backgroundColor: colors.surface },
        headerTitleStyle: { color: colors.textPrimary },
        tabBarActiveTintColor: colors.primary,
        tabBarInactiveTintColor: colors.textSecondary,
        tabBarStyle: { backgroundColor: colors.surface, borderTopColor: colors.border },
        tabBarIcon: ({ color, size }) => (
          <Ionicons name={TAB_ICONS[route.name as keyof MainTabParamList]} color={color} size={size} />
        ),
      })}
    >
      <Tab.Screen name="Dashboard" component={DashboardScreen} />
      <Tab.Screen name="Customers" component={CustomersScreen} />
      <Tab.Screen name="Products" component={ProductsScreen} />
      <Tab.Screen name="Cart" component={CartScreen} />
      <Tab.Screen name="More" component={MoreStack} options={{ headerShown: false }} />
    </Tab.Navigator>
  );
}
