package com.shahbazcom.sales.presentation.dto.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.Set;

public record CreateUserRequest(
        @NotBlank String username,
        @NotBlank @Email String email,
        String phone,
        @NotBlank String fullName,
        @NotBlank String password,
        @NotEmpty Set<String> roleCodes) {}
