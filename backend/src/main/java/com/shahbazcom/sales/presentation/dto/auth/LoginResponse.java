package com.shahbazcom.sales.presentation.dto.auth;

import com.shahbazcom.sales.presentation.dto.user.UserSummaryResponse;

public record LoginResponse(String accessToken, String refreshToken, String tokenType, UserSummaryResponse user) {

    public static LoginResponse of(String accessToken, String refreshToken, UserSummaryResponse user) {
        return new LoginResponse(accessToken, refreshToken, "Bearer", user);
    }
}
