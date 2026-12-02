package com.shahbazcom.sales.presentation.controller;

import com.shahbazcom.sales.application.service.RoleApplicationService;
import com.shahbazcom.sales.presentation.dto.role.RoleResponse;
import com.shahbazcom.sales.presentation.mapper.RoleDtoMapper;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/roles")
public class RoleController {

    private final RoleApplicationService roleApplicationService;

    public RoleController(RoleApplicationService roleApplicationService) {
        this.roleApplicationService = roleApplicationService;
    }

    @GetMapping
    public List<RoleResponse> listRoles() {
        return roleApplicationService.listRoles().stream().map(RoleDtoMapper::toResponse).toList();
    }
}
