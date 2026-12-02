package com.shahbazcom.sales.infrastructure.persistence.jdbc;

import com.shahbazcom.sales.domain.service.SalesNumberGenerator;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class JdbcSalesNumberGenerator implements SalesNumberGenerator {

    private final JdbcTemplate jdbcTemplate;

    public JdbcSalesNumberGenerator(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public String nextSaleNumber() {
        return format("SALE", "sale_number_seq");
    }

    @Override
    public String nextInvoiceNumber() {
        return format("INV", "invoice_number_seq");
    }

    @Override
    public String nextPaymentNumber() {
        return format("PMT", "payment_number_seq");
    }

    private String format(String prefix, String sequenceName) {
        Long next = jdbcTemplate.queryForObject("SELECT nextval('" + sequenceName + "')", Long.class);
        return String.format("%s-%06d", prefix, next);
    }
}
