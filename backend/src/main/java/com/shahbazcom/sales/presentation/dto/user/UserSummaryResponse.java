package com.shahbazcom.sales.presentation.dto.user;

import java.util.List;
import java.util.UUID;

public record UserSummaryResponse(
        UUID id, String username, String email, String fullName, String status, List<String> roles) {}
