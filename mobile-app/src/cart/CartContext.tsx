import { createContext, useCallback, useContext, useMemo, useState, type ReactNode } from "react";
import type { Customer, Product } from "../api/types";

export interface CartLine {
  product: Product;
  quantity: number;
}

interface CartContextValue {
  customer: Customer | null;
  lines: CartLine[];
  setCustomer: (customer: Customer | null) => void;
  addProduct: (product: Product) => void;
  updateQuantity: (productId: string, quantity: number) => void;
  removeLine: (productId: string) => void;
  clear: () => void;
  /** Replaces the customer and lines wholesale - used to load a saved draft invoice back into the cart for editing. */
  loadCart: (customer: Customer, lines: CartLine[]) => void;
  subtotal: number;
  taxTotal: number;
  grandTotal: number;
}

const CartContext = createContext<CartContextValue | undefined>(undefined);

/**
 * Builds the in-progress cart only - "Post Sale" (CartScreen) hands the finished cart to
 * SyncContext.saveDraftSale, which is what actually creates the offline-queued pending_sales row
 * and assigns it a client_transaction_id (see src/offline/).
 */
export function CartProvider({ children }: { children: ReactNode }) {
  const [customer, setCustomer] = useState<Customer | null>(null);
  const [lines, setLines] = useState<CartLine[]>([]);

  const addProduct = useCallback((product: Product) => {
    setLines((prev) => {
      const existing = prev.find((line) => line.product.id === product.id);
      if (existing) {
        return prev.map((line) =>
          line.product.id === product.id ? { ...line, quantity: line.quantity + 1 } : line,
        );
      }
      return [...prev, { product, quantity: 1 }];
    });
  }, []);

  const updateQuantity = useCallback((productId: string, quantity: number) => {
    setLines((prev) =>
      quantity <= 0
        ? prev.filter((line) => line.product.id !== productId)
        : prev.map((line) => (line.product.id === productId ? { ...line, quantity } : line)),
    );
  }, []);

  const removeLine = useCallback((productId: string) => {
    setLines((prev) => prev.filter((line) => line.product.id !== productId));
  }, []);

  const clear = useCallback(() => {
    setLines([]);
    setCustomer(null);
  }, []);

  const loadCart = useCallback((loadedCustomer: Customer, loadedLines: CartLine[]) => {
    setCustomer(loadedCustomer);
    setLines(loadedLines);
  }, []);

  const { subtotal, taxTotal } = useMemo(() => {
    return lines.reduce(
      (acc, line) => {
        const unitPrice = Number(line.product.salePrice);
        const taxRate = Number(line.product.taxRatePercent) / 100;
        const lineSubtotal = unitPrice * line.quantity;
        return {
          subtotal: acc.subtotal + lineSubtotal,
          taxTotal: acc.taxTotal + lineSubtotal * taxRate,
        };
      },
      { subtotal: 0, taxTotal: 0 },
    );
  }, [lines]);

  const value: CartContextValue = {
    customer,
    lines,
    setCustomer,
    addProduct,
    updateQuantity,
    removeLine,
    clear,
    loadCart,
    subtotal,
    taxTotal,
    grandTotal: subtotal + taxTotal,
  };

  return <CartContext.Provider value={value}>{children}</CartContext.Provider>;
}

export function useCart(): CartContextValue {
  const context = useContext(CartContext);
  if (!context) {
    throw new Error("useCart must be used within a CartProvider");
  }
  return context;
}
