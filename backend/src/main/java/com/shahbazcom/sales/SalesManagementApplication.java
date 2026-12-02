package com.shahbazcom.sales;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.web.config.EnableSpringDataWebSupport;

// VIA_DTO: serializes Page<T> responses (e.g. GET /api/v1/users) through Spring Data's
// stable PagedModel shape instead of PageImpl's internals, which Spring Data warns are not
// guaranteed to stay stable across versions.
@SpringBootApplication
@EnableSpringDataWebSupport(pageSerializationMode = EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO)
public class SalesManagementApplication {

    public static void main(String[] args) {
        SpringApplication.run(SalesManagementApplication.class, args);
    }
}
