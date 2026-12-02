import { Ionicons } from "@expo/vector-icons";
import { createBottomTabNavigator } from "@react-navigation/bottom-tabs";
import { DashboardScreen } from "../screens/DashboardScreen";
import { CustomersScreen } from "../screens/CustomersScreen";
import { ProductsScreen } from "../screens/ProductsScreen";
import { CartScreen } from "../screens/CartScreen";
import { PaymentsScreen } from "../screens/PaymentsScreen";
import { HistoryScreen } from "../screens/HistoryScreen";

export type MainTabParamList = {
  Dashboard: undefined;
  Customers: undefined;
  Products: undefined;
  Cart: undefined;
  Payments: undefined;
  History: undefined;
};

type IconName = keyof typeof Ionicons.glyphMap;

const TAB_ICONS: Record<keyof MainTabParamList, IconName> = {
  Dashboard: "grid-outline",
  Customers: "people-outline",
  Products: "cube-outline",
  Cart: "cart-outline",
  Payments: "cash-outline",
  History: "time-outline",
};

const Tab = createBottomTabNavigator<MainTabParamList>();

export function MainTabs() {
  return (
    <Tab.Navigator
      screenOptions={({ route }) => ({
        headerTitleAlign: "center",
        tabBarIcon: ({ color, size }) => (
          <Ionicons name={TAB_ICONS[route.name as keyof MainTabParamList]} color={color} size={size} />
        ),
      })}
    >
      <Tab.Screen name="Dashboard" component={DashboardScreen} />
      <Tab.Screen name="Customers" component={CustomersScreen} />
      <Tab.Screen name="Products" component={ProductsScreen} />
      <Tab.Screen name="Cart" component={CartScreen} />
      <Tab.Screen name="Payments" component={PaymentsScreen} />
      <Tab.Screen name="History" component={HistoryScreen} />
    </Tab.Navigator>
  );
}
