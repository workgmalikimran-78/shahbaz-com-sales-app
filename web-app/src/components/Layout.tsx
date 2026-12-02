import { useState, type MouseEvent } from "react";
import { NavLink, Outlet, useNavigate } from "react-router-dom";
import {
  AppBar,
  Avatar,
  Badge,
  Box,
  Divider,
  Drawer,
  IconButton,
  List,
  ListItem,
  ListItemButton,
  ListItemIcon,
  ListItemText,
  Menu,
  MenuItem,
  Popover,
  Toolbar,
  Tooltip,
  Typography,
} from "@mui/material";
import DashboardIcon from "@mui/icons-material/Dashboard";
import PeopleIcon from "@mui/icons-material/People";
import Inventory2Icon from "@mui/icons-material/Inventory2";
import WarehouseIcon from "@mui/icons-material/Warehouse";
import CategoryIcon from "@mui/icons-material/Category";
import ManageAccountsIcon from "@mui/icons-material/ManageAccounts";
import SecurityIcon from "@mui/icons-material/Security";
import ReceiptLongIcon from "@mui/icons-material/ReceiptLong";
import PaymentsIcon from "@mui/icons-material/Payments";
import AssessmentIcon from "@mui/icons-material/Assessment";
import SettingsIcon from "@mui/icons-material/Settings";
import NotificationsIcon from "@mui/icons-material/Notifications";
import { useAuth } from "../auth/AuthContext";
import { useNotifications } from "../notifications/NotificationsContext";

const DRAWER_WIDTH = 240;

const NAV_ITEMS = [
  { to: "/", label: "Dashboard", icon: <DashboardIcon /> },
  { to: "/customers", label: "Customers", icon: <PeopleIcon /> },
  { to: "/products", label: "Products", icon: <Inventory2Icon /> },
  { to: "/categories", label: "Categories", icon: <CategoryIcon /> },
  { to: "/warehouses", label: "Warehouses", icon: <WarehouseIcon /> },
  { to: "/inventory", label: "Inventory", icon: <Inventory2Icon /> },
  { to: "/invoices", label: "Invoices", icon: <ReceiptLongIcon /> },
  { to: "/payments", label: "Payments", icon: <PaymentsIcon /> },
  { to: "/reports", label: "Reports", icon: <AssessmentIcon /> },
];

const ADMIN_NAV_ITEMS = [
  { to: "/users", label: "Users", icon: <ManageAccountsIcon /> },
  { to: "/roles", label: "Roles", icon: <SecurityIcon /> },
  { to: "/settings", label: "Settings", icon: <SettingsIcon /> },
];

export function Layout() {
  const { user, logout, hasRole } = useAuth();
  const { notifications, unreadCount, isConnected, markAllRead } = useNotifications();
  const navigate = useNavigate();
  const [menuAnchor, setMenuAnchor] = useState<HTMLElement | null>(null);
  const [notificationsAnchor, setNotificationsAnchor] = useState<HTMLElement | null>(null);

  const isAdmin = hasRole("SUPER_ADMIN") || hasRole("ADMIN");

  function openNotifications(event: MouseEvent<HTMLElement>) {
    setNotificationsAnchor(event.currentTarget);
    markAllRead();
  }

  async function handleLogout() {
    setMenuAnchor(null);
    await logout();
    navigate("/login");
  }

  return (
    <Box sx={{ display: "flex" }}>
      <AppBar position="fixed" sx={{ zIndex: (t) => t.zIndex.drawer + 1 }}>
        <Toolbar sx={{ display: "flex", justifyContent: "space-between" }}>
          <Typography variant="h6" noWrap>
            Sales Management — Admin
          </Typography>
          <Box sx={{ display: "flex", alignItems: "center", gap: 1 }}>
            <Tooltip title={isConnected ? "Live notifications connected" : "Live notifications disconnected"}>
              <IconButton onClick={openNotifications} color="inherit">
                <Badge badgeContent={unreadCount} color="error" max={99}>
                  <NotificationsIcon />
                </Badge>
              </IconButton>
            </Tooltip>
            <IconButton onClick={(e) => setMenuAnchor(e.currentTarget)} color="inherit">
              <Avatar sx={{ width: 32, height: 32 }}>{user?.fullName.charAt(0) ?? "?"}</Avatar>
            </IconButton>
          </Box>
          <Popover
            anchorEl={notificationsAnchor}
            open={Boolean(notificationsAnchor)}
            onClose={() => setNotificationsAnchor(null)}
            anchorOrigin={{ vertical: "bottom", horizontal: "right" }}
            transformOrigin={{ vertical: "top", horizontal: "right" }}
          >
            <List sx={{ width: 360, maxHeight: 420, overflowY: "auto" }} dense>
              {notifications.length === 0 && (
                <ListItem>
                  <ListItemText primary="No notifications yet" secondary="New invoices, payments, and low-stock alerts appear here live." />
                </ListItem>
              )}
              {notifications.map((n) => (
                <ListItem key={n.id} divider>
                  <ListItemText
                    primary={n.title}
                    secondary={`${n.message} · ${new Date(n.occurredAt).toLocaleTimeString()}`}
                  />
                </ListItem>
              ))}
            </List>
          </Popover>
          <Menu anchorEl={menuAnchor} open={Boolean(menuAnchor)} onClose={() => setMenuAnchor(null)}>
            <MenuItem disabled>{user?.fullName}</MenuItem>
            <MenuItem disabled>{user?.roles.join(", ")}</MenuItem>
            <Divider />
            <MenuItem onClick={handleLogout}>Log out</MenuItem>
          </Menu>
        </Toolbar>
      </AppBar>
      <Drawer
        variant="permanent"
        sx={{
          width: DRAWER_WIDTH,
          flexShrink: 0,
          [`& .MuiDrawer-paper`]: { width: DRAWER_WIDTH, boxSizing: "border-box" },
        }}
      >
        <Toolbar />
        <List>
          {NAV_ITEMS.map((item) => (
            <ListItemButton key={item.to} component={NavLink} to={item.to} end={item.to === "/"}>
              <ListItemIcon>{item.icon}</ListItemIcon>
              <ListItemText primary={item.label} />
            </ListItemButton>
          ))}
          {isAdmin && <Divider sx={{ my: 1 }} />}
          {isAdmin &&
            ADMIN_NAV_ITEMS.map((item) => (
              <ListItemButton key={item.to} component={NavLink} to={item.to}>
                <ListItemIcon>{item.icon}</ListItemIcon>
                <ListItemText primary={item.label} />
              </ListItemButton>
            ))}
        </List>
      </Drawer>
      <Box component="main" sx={{ flexGrow: 1, minWidth: 0, p: 3 }}>
        <Toolbar />
        <Outlet />
      </Box>
    </Box>
  );
}
