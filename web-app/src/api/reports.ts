import { apiClient } from "./client";

export interface SalesSummary {
  totalSales: string;
  saleCount: number;
  totalTax: string;
  totalDiscount: string;
}

export interface DailySalesPoint {
  date: string;
  total: string;
}

export interface TopProduct {
  productId: string;
  productName: string;
  quantitySold: string;
  revenue: string;
}

export interface TopCustomer {
  customerId: string;
  customerName: string;
  totalPurchased: string;
}

export interface ReceivablesAging {
  totalOutstanding: string;
  current: string;
  overdue1To30Days: string;
  overdue31To60Days: string;
  overdue61PlusDays: string;
}

export interface LowStockProduct {
  productId: string;
  productName: string;
  warehouseId: string;
  warehouseName: string;
  quantityOnHand: string;
  minStockLevel: string;
}

export interface PaymentCollectionSummary {
  totalCollected: string;
  paymentCount: number;
}

export interface SalesmanLeaderboardEntry {
  salesmanId: string;
  salesmanName: string;
  totalSales: string;
  saleCount: number;
}

export interface InvoiceReportLineItem {
  sku: string | null;
  productName: string;
  categoryName: string | null;
  quantity: string;
  unitPrice: string;
  lineTotal: string;
}

export interface InvoiceReportEntry {
  saleId: string;
  invoiceNumber: string | null;
  postedAt: string;
  customerId: string;
  customerName: string;
  customerCode: string | null;
  salesmanId: string;
  salesmanName: string;
  vehicleNo: string | null;
  items: InvoiceReportLineItem[];
  quantityTotal: string;
  grandTotal: string;
  discountTotal: string;
  cashTotal: string;
  chequeTotal: string;
  paymentNumbers: string | null;
  chequeNumbers: string | null;
  bankNames: string | null;
  chequeClearingDate: string | null;
  remarks: string | null;
}

export interface InvoiceReportProductSummary {
  productName: string;
  quantityTotal: string;
}

export interface InvoiceReportCategorySummary {
  categoryName: string;
  quantityTotal: string;
  products: InvoiceReportProductSummary[];
}

export interface InvoiceReport {
  entries: InvoiceReportEntry[];
  categorySummary: InvoiceReportCategorySummary[];
  grandAmountTotal: string;
  grandDiscountTotal: string;
  grandCashTotal: string;
  grandChequeTotal: string;
}

function isoDate(date: Date): string {
  return date.toISOString().slice(0, 10);
}

export function today(): string {
  return isoDate(new Date());
}

export function daysAgo(days: number): string {
  const date = new Date();
  date.setDate(date.getDate() - days);
  return isoDate(date);
}

export async function getSalesSummary(from: string, to: string): Promise<SalesSummary> {
  const response = await apiClient.get<SalesSummary>("/api/v1/reports/sales-summary", { params: { from, to } });
  return response.data;
}

export async function getSalesTrend(days = 14): Promise<DailySalesPoint[]> {
  const response = await apiClient.get<DailySalesPoint[]>("/api/v1/reports/sales-trend", { params: { days } });
  return response.data;
}

export async function getTopProducts(from: string, to: string, limit = 5): Promise<TopProduct[]> {
  const response = await apiClient.get<TopProduct[]>("/api/v1/reports/top-products", { params: { from, to, limit } });
  return response.data;
}

export async function getTopCustomers(from: string, to: string, limit = 5): Promise<TopCustomer[]> {
  const response = await apiClient.get<TopCustomer[]>("/api/v1/reports/top-customers", {
    params: { from, to, limit },
  });
  return response.data;
}

export async function getReceivablesAging(): Promise<ReceivablesAging> {
  const response = await apiClient.get<ReceivablesAging>("/api/v1/reports/receivables-aging");
  return response.data;
}

export async function getLowStockProducts(limit = 20): Promise<LowStockProduct[]> {
  const response = await apiClient.get<LowStockProduct[]>("/api/v1/reports/low-stock", { params: { limit } });
  return response.data;
}

export async function getPaymentCollectionSummary(from: string, to: string): Promise<PaymentCollectionSummary> {
  const response = await apiClient.get<PaymentCollectionSummary>("/api/v1/reports/payment-collection", {
    params: { from, to },
  });
  return response.data;
}

export async function getSalesmanLeaderboard(
  from: string,
  to: string,
  limit = 10,
): Promise<SalesmanLeaderboardEntry[]> {
  const response = await apiClient.get<SalesmanLeaderboardEntry[]>("/api/v1/reports/salesman-leaderboard", {
    params: { from, to, limit },
  });
  return response.data;
}

export async function getInvoiceReport(
  from: string,
  to: string,
  customerId?: string,
  salesmanId?: string,
): Promise<InvoiceReport> {
  const response = await apiClient.get<InvoiceReport>("/api/v1/reports/invoice-report", {
    params: { from, to, customerId, salesmanId },
  });
  return response.data;
}
