package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.EmailDeliveryLog;

public interface EmailDeliveryLogRepository {

    EmailDeliveryLog save(EmailDeliveryLog log);
}
