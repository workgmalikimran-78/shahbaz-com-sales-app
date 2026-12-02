package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.Notification;

public interface NotificationRepository {

    Notification save(Notification notification);
}
