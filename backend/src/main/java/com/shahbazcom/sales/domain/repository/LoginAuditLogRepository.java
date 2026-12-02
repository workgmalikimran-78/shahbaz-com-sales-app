package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.LoginAuditLog;

public interface LoginAuditLogRepository {

    LoginAuditLog save(LoginAuditLog loginAuditLog);
}
