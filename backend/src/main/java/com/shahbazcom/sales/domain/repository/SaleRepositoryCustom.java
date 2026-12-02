package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.Sale;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface SaleRepositoryCustom {

    Page<Sale> search(SaleSearchCriteria criteria, Pageable pageable);

    /** Aggregate (count, sum of grandTotal) of POSTED sales, optionally scoped to one salesman and/or a postedAt range. */
    SalesSummary summarize(UUID salesmanId, Instant from, Instant to);
}
