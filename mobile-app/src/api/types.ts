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

export interface LoginResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  user: UserSummary;
}

export interface Customer {
  id: string;
  customerCode: string;
  name: string;
  contactPerson: string | null;
  mobile: string | null;
  whatsappNumber: string | null;
  email: string | null;
  outstandingBalance: string;
  creditLimit: string;
  assignedSalesmanId: string | null;
  assignedSalesmanName: string | null;
  status: "ACTIVE" | "DEACTIVATED";
}

export interface Product {
  id: string;
  sku: string;
  barcode: string | null;
  name: string;
  description: string | null;
  categoryName: string | null;
  uom: string;
  salePrice: string;
  taxRatePercent: string;
  status: "ACTIVE" | "DISCONTINUED";
}

export interface ProductCategory {
  id: string;
  name: string;
  parentCategoryId: string | null;
}

export interface CreateSaleItemRequest {
  productId: string;
  quantity: number;
  discountAmount?: number | null;
}

export interface CreateSaleRequest {
  customerId: string;
  items: CreateSaleItemRequest[];
  idempotencyKey: string;
  clientTransactionId: string;
  originalCreatedAt: string;
  vehicleNo?: string | null;
  referenceNo?: string | null;
  cartageAmount?: number | null;
  comments?: string | null;
}

export interface SaleItemResponse {
  id: string;
  productId: string;
  productName: string;
  productSku: string;
  quantity: string;
  unitPrice: string;
  discountAmount: string;
  taxAmount: string;
  lineTotal: string;
}

export interface SalesSummary {
  count: number;
  totalAmount: string;
}

export interface SaleResponse {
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
  vehicleNo: string | null;
  referenceNo: string | null;
  cartageAmount: string;
  comments: string | null;
  items: SaleItemResponse[];
  postedAt: string | null;
}

export interface InvoiceResponse {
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

export type PaymentInstrumentType = "CASH" | "CHEQUE";

export interface CreatePaymentAllocationRequest {
  invoiceId: string;
  amount: number;
  instrumentType: PaymentInstrumentType;
  chequeNumber?: string | null;
  bankName?: string | null;
  clearingDate?: string | null;
}

export interface CreatePaymentRequest {
  customerId: string;
  amount: number;
  paymentMethod: PaymentMethod;
  idempotencyKey: string;
  notes?: string | null;
  discountAmount?: number | null;
  relatedPaymentId?: string | null;
  receivedAt?: string | null;
  allocations: CreatePaymentAllocationRequest[];
}

export interface PaymentAllocationResponse {
  invoiceId: string;
  invoiceNumber: string;
  allocatedAmount: string;
  instrumentType: PaymentInstrumentType;
  chequeNumber: string | null;
  bankName: string | null;
  clearingDate: string | null;
}

export interface PaymentResponse {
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
  notes: string | null;
  discountAmount: string;
  relatedPaymentId: string | null;
  relatedPaymentNumber: string | null;
  postedAt: string | null;
  allocations: PaymentAllocationResponse[];
}
