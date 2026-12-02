package com.shahbazcom.sales.infrastructure.persistence.jdbc;

import com.shahbazcom.sales.domain.service.CustomerCodeGenerator;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class JdbcCustomerCodeGenerator implements CustomerCodeGenerator {

    private final JdbcTemplate jdbcTemplate;

    public JdbcCustomerCodeGenerator(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public String nextCustomerCode() {
        Long next = jdbcTemplate.queryForObject("SELECT nextval('customer_code_seq')", Long.class);
        return String.format("CUST-%06d", next);
    }
}
