package com.shahbazcom.sales.presentation.mapper;

import com.shahbazcom.sales.domain.model.Role;
import com.shahbazcom.sales.presentation.dto.role.RoleResponse;

public final class RoleDtoMapper {

    private RoleDtoMapper() {}

    public static RoleResponse toResponse(Role role) {
        return new RoleResponse(role.getId(), role.getCode(), role.getName(), role.getDescription());
    }
}
