import { Ionicons } from "@expo/vector-icons";
import { createBottomTabNavigator } from "@react-navigation/bottom-tabs";
import type { NavigatorScreenParams } from "@react-navigation/native";
import { DashboardScreen } from "../screens/DashboardScreen";
import { CartScreen } from "../screens/CartScreen";
import { PaymentsScreen } from "../screens/PaymentsScreen";
import { MoreStack, type MoreStackParamList } from "./MoreStack";
import { useAppTheme } from "../theme";

export type MainTabParamList = {
  Dashboard: undefined;
  Cart: undefined;
  Payments: undefined;
  More: NavigatorScreenParams<MoreStackParamList> | undefined;
};

type IconName = keyof typeof Ionicons.glyphMap;

const TAB_ICONS: Record<keyof MainTabParamList, IconName> = {
  Dashboard: "grid-outline",
  Cart: "receipt-outline",
  Payments: "cash-outline",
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
      <Tab.Screen name="Cart" component={CartScreen} options={{ title: "Invoice", tabBarLabel: "Invoice" }} />
      <Tab.Screen name="Payments" component={PaymentsScreen} />
      <Tab.Screen name="More" component={MoreStack} options={{ headerShown: false }} />
    </Tab.Navigator>
  );
}
