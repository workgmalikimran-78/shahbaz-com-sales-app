package com.shahbazcom.sales.presentation.dto.user;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record UserProfileResponse(
        UUID id,
        String username,
        String email,
        String phone,
        String fullName,
        String status,
        List<String> roles,
        Instant lastLoginAt) {}
