package com.shahbazcom.sales.domain.service;

public interface SalesNumberGenerator {

    String nextSaleNumber();

    String nextInvoiceNumber();

    String nextPaymentNumber();
}
