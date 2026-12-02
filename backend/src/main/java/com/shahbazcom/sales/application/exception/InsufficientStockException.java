package com.shahbazcom.sales.application.exception;

import java.math.BigDecimal;

public class InsufficientStockException extends RuntimeException {

    public InsufficientStockException(BigDecimal available, BigDecimal requested) {
        super("Insufficient stock: available=" + available + ", requested=" + requested);
    }
}
