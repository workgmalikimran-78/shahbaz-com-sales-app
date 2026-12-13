import { useState, type MouseEvent } from "react";
import { NavLink, Outlet, useNavigate } from "react-router-dom";
import {
  AppBar,
  Avatar,
  Badge,
  Box,
  Chip,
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
import HubIcon from "@mui/icons-material/Hub";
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
import ListAltIcon from "@mui/icons-material/ListAlt";
import SettingsIcon from "@mui/icons-material/Settings";
import NotificationsIcon from "@mui/icons-material/Notifications";
import LightModeIcon from "@mui/icons-material/LightMode";
import DarkModeIcon from "@mui/icons-material/DarkMode";
import { useAuth } from "../auth/AuthContext";
import { useNotifications } from "../notifications/NotificationsContext";
import { useThemeMode } from "../theme/ThemeModeContext";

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
  { to: "/reports/invoice-report", label: "Invoice Report", icon: <ListAltIcon /> },
];

const ADMIN_NAV_ITEMS = [
  { to: "/users", label: "Users", icon: <ManageAccountsIcon /> },
  { to: "/roles", label: "Roles", icon: <SecurityIcon /> },
  { to: "/settings", label: "Settings", icon: <SettingsIcon /> },
];

const navItemSx = {
  borderRadius: 2,
  mx: 1,
  mb: 0.5,
  "&.active": {
    backgroundColor: "rgba(139, 92, 246, 0.16)",
    borderLeft: "3px solid",
    borderLeftColor: "primary.main",
    "& .MuiListItemIcon-root": { color: "primary.main" },
    "& .MuiListItemText-primary": { color: "primary.main", fontWeight: 600 },
  },
};

export function Layout() {
  const { user, logout, hasRole } = useAuth();
  const { notifications, unreadCount, isConnected, markAllRead } = useNotifications();
  const { mode, toggleMode } = useThemeMode();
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
      <AppBar
        position="fixed"
        elevation={0}
        sx={{ zIndex: (t) => t.zIndex.drawer + 1, borderBottom: "1px solid rgba(139, 92, 246, 0.15)" }}
      >
        <Toolbar sx={{ display: "flex", justifyContent: "space-between" }}>
          <Box sx={{ display: "flex", alignItems: "center", gap: 1.5 }}>
            <Typography variant="h6" noWrap>
              Sales Management — Admin
            </Typography>
            <Chip
              size="small"
              label={isConnected ? "Live" : "Offline"}
              color={isConnected ? "success" : "default"}
              sx={{ fontWeight: 600, height: 22 }}
            />
          </Box>
          <Box sx={{ display: "flex", alignItems: "center", gap: 1 }}>
            <Tooltip title={mode === "dark" ? "Switch to light mode" : "Switch to dark mode"}>
              <IconButton onClick={toggleMode} color="inherit">
                {mode === "dark" ? <LightModeIcon /> : <DarkModeIcon />}
              </IconButton>
            </Tooltip>
            <Tooltip title={isConnected ? "Live notifications connected" : "Live notifications disconnected"}>
              <IconButton onClick={openNotifications} color="inherit">
                <Badge badgeContent={unreadCount} color="error" max={99}>
                  <NotificationsIcon />
                </Badge>
              </IconButton>
            </Tooltip>
            <IconButton onClick={(e) => setMenuAnchor(e.currentTarget)} color="inherit">
              <Avatar sx={{ width: 32, height: 32, bgcolor: "primary.main" }}>
                {user?.fullName.charAt(0) ?? "?"}
              </Avatar>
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
          [`& .MuiDrawer-paper`]: {
            width: DRAWER_WIDTH,
            boxSizing: "border-box",
            borderRight: "1px solid rgba(139, 92, 246, 0.15)",
          },
        }}
      >
        <Box sx={{ display: "flex", alignItems: "center", gap: 1.5, px: 2.5, py: 2.5 }}>
          <Box
            sx={{
              width: 36,
              height: 36,
              borderRadius: 2,
              display: "flex",
              alignItems: "center",
              justifyContent: "center",
              background: "linear-gradient(135deg, #8B5CF6, #22D3EE)",
            }}
          >
            <HubIcon sx={{ color: "#0B0E17", fontSize: 20 }} />
          </Box>
          <Box>
            <Typography variant="subtitle1" sx={{ fontWeight: 700, lineHeight: 1.2 }}>
              Sales Mgmt
            </Typography>
            <Typography variant="caption" color="text.secondary">
              Enterprise
            </Typography>
          </Box>
        </Box>
        <Divider sx={{ borderColor: "rgba(139, 92, 246, 0.15)" }} />
        <List sx={{ pt: 1 }}>
          {NAV_ITEMS.map((item) => (
            <ListItemButton
              key={item.to}
              component={NavLink}
              to={item.to}
              end={item.to === "/"}
              sx={navItemSx}
            >
              <ListItemIcon>{item.icon}</ListItemIcon>
              <ListItemText primary={item.label} />
            </ListItemButton>
          ))}
          {isAdmin && <Divider sx={{ my: 1, borderColor: "rgba(139, 92, 246, 0.15)" }} />}
          {isAdmin &&
            ADMIN_NAV_ITEMS.map((item) => (
              <ListItemButton key={item.to} component={NavLink} to={item.to} sx={navItemSx}>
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
