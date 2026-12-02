package com.shahbazcom.sales.presentation.dto.role;

import java.util.UUID;

public record RoleResponse(UUID id, String code, String name, String description) {}
