package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.MessageDeliveryLog;

public interface MessageDeliveryLogRepository {

    MessageDeliveryLog save(MessageDeliveryLog log);
}
