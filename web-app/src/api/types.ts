export interface ApiErrorResponse {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string;
}

export interface Page<T> {
  content: T[];
  page: {
    size: number;
    number: number;
    totalElements: number;
    totalPages: number;
  };
}

export interface UserSummary {
  id: string;
  username: string;
  email: string;
  fullName: string;
  status: "ACTIVE" | "DEACTIVATED" | "LOCKED";
  roles: string[];
}

export interface UserProfile extends UserSummary {
  phone: string | null;
  lastLoginAt: string | null;
}

export interface LoginResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  user: UserSummary;
}

export interface Role {
  id: string;
  code: string;
  name: string;
  description: string | null;
}

export interface Customer {
  id: string;
  customerCode: string;
  name: string;
  contactPerson: string | null;
  mobile: string | null;
  whatsappNumber: string | null;
  email: string | null;
  taxRegistrationNo: string | null;
  openingBalance: string;
  creditLimit: string;
  paymentTermsDays: number;
  assignedSalesmanId: string | null;
  assignedSalesmanName: string | null;
  outstandingBalance: string;
  status: "ACTIVE" | "DEACTIVATED";
}

export interface ProductCategory {
  id: string;
  name: string;
  parentCategoryId: string | null;
}

export interface Product {
  id: string;
  sku: string;
  barcode: string | null;
  name: string;
  description: string | null;
  categoryId: string | null;
  categoryName: string | null;
  uom: string;
  purchasePrice: string;
  salePrice: string;
  taxRatePercent: string;
  minStockLevel: string;
  status: "ACTIVE" | "DISCONTINUED";
}

export interface Warehouse {
  id: string;
  code: string;
  name: string;
  address: string | null;
  defaultWarehouse: boolean;
  status: "ACTIVE" | "INACTIVE";
}

export interface CompanySettings {
  id: string;
  companyName: string;
  headOfficeAddress: string | null;
  factoryAddress: string | null;
  taxRegistrationNo: string | null;
  defaultCurrency: string;
  invoicePrefix: string;
  logoDataUri: string | null;
  adminNotificationEmail: string | null;
}

export interface Inventory {
  id: string;
  productId: string;
  productName: string;
  warehouseId: string;
  warehouseName: string;
  quantityOnHand: string;
  reservedQuantity: string;
  availableQuantity: string;
}

export interface SaleItem {
  id: string;
  productId: string;
  productName: string;
  quantity: string;
  unitPrice: string;
  discountAmount: string;
  taxAmount: string;
  lineTotal: string;
}

export interface Sale {
  id: string;
  saleNumber: string | null;
  customerId: string;
  customerName: string;
  salesmanId: string;
  salesmanName: string;
  status: "DRAFT" | "POSTED" | "VOID";
  subtotal: string;
  discountTotal: string;
  taxTotal: string;
  grandTotal: string;
  items: SaleItem[];
  postedAt: string | null;
}

export interface Invoice {
  id: string;
  invoiceNumber: string;
  saleId: string;
  saleNumber: string | null;
  customerId: string;
  customerName: string;
  status: "ISSUED" | "PAID" | "PARTIALLY_PAID" | "VOID";
  totalAmount: string;
  amountPaid: string;
  balanceDue: string;
  dueDate: string | null;
}

export interface InvoiceEmailResult {
  customerEmail: string | null;
  customerEmailSent: boolean;
  customerEmailError: string | null;
  adminEmail: string | null;
  adminEmailSent: boolean;
  adminEmailError: string | null;
}

export interface InvoiceWhatsAppResult {
  whatsappNumber: string | null;
  whatsappSent: boolean;
  whatsappError: string | null;
}

export interface PaymentEmailResult {
  customerEmail: string | null;
  customerEmailSent: boolean;
  customerEmailError: string | null;
  adminEmail: string | null;
  adminEmailSent: boolean;
  adminEmailError: string | null;
}

export interface PaymentWhatsAppResult {
  whatsappNumber: string | null;
  whatsappSent: boolean;
  whatsappError: string | null;
}

export type PaymentMethod = "CASH" | "BANK_TRANSFER" | "CHEQUE" | "MIXED" | "OTHER";

export interface PaymentAllocation {
  invoiceId: string;
  invoiceNumber: string;
  allocatedAmount: string;
}

export interface Payment {
  id: string;
  paymentNumber: string | null;
  customerId: string;
  customerName: string;
  amount: string;
  paymentMethod: PaymentMethod;
  status: "DRAFT" | "RECORDED" | "ALLOCATED" | "REVERSED";
  receivedAt: string;
  receivedById: string | null;
  receivedByName: string | null;
  allocations: PaymentAllocation[];
}
