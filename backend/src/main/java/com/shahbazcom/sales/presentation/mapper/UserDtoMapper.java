package com.shahbazcom.sales.presentation.mapper;

import com.shahbazcom.sales.domain.model.Role;
import com.shahbazcom.sales.domain.model.User;
import com.shahbazcom.sales.presentation.dto.user.UserProfileResponse;
import com.shahbazcom.sales.presentation.dto.user.UserSummaryResponse;
import java.util.List;

public final class UserDtoMapper {

    private UserDtoMapper() {}

    public static UserSummaryResponse toSummary(User user) {
        return new UserSummaryResponse(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getFullName(),
                user.getStatus().name(),
                roleCodes(user));
    }

    public static UserProfileResponse toProfile(User user) {
        return new UserProfileResponse(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getPhone(),
                user.getFullName(),
                user.getStatus().name(),
                roleCodes(user),
                user.getLastLoginAt());
    }

    private static List<String> roleCodes(User user) {
        return user.getRoles().stream().map(Role::getCode).toList();
    }
}
