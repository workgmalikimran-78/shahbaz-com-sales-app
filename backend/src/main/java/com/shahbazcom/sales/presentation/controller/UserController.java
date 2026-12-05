package com.shahbazcom.sales.presentation.controller;

import com.shahbazcom.sales.application.service.CreateUserCommand;
import com.shahbazcom.sales.application.service.UserProfileApplicationService;
import com.shahbazcom.sales.domain.model.User;
import com.shahbazcom.sales.infrastructure.security.UserPrincipal;
import com.shahbazcom.sales.presentation.dto.user.CreateUserRequest;
import com.shahbazcom.sales.presentation.dto.user.UpdateProfileRequest;
import com.shahbazcom.sales.presentation.dto.user.UserProfileResponse;
import com.shahbazcom.sales.presentation.dto.user.UserSummaryResponse;
import com.shahbazcom.sales.presentation.mapper.UserDtoMapper;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserProfileApplicationService userProfileApplicationService;

    public UserController(UserProfileApplicationService userProfileApplicationService) {
        this.userProfileApplicationService = userProfileApplicationService;
    }

    @GetMapping("/me")
    public UserProfileResponse getMyProfile(@AuthenticationPrincipal UserPrincipal principal) {
        User user = userProfileApplicationService.getById(principal.getUser().getId());
        return UserDtoMapper.toProfile(user);
    }

    @PutMapping("/me")
    public UserProfileResponse updateMyProfile(
            @AuthenticationPrincipal UserPrincipal principal, @Valid @RequestBody UpdateProfileRequest request) {
        User updated = userProfileApplicationService.updateProfile(
                principal.getUser().getId(), request.fullName(), request.phone());
        return UserDtoMapper.toProfile(updated);
    }

    @GetMapping
    @PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('ADMIN')")
    public Page<UserSummaryResponse> listUsers(Pageable pageable) {
        return userProfileApplicationService.listUsers(pageable).map(UserDtoMapper::toSummary);
    }

    @PostMapping
    @PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public UserSummaryResponse create(@Valid @RequestBody CreateUserRequest request) {
        User user = userProfileApplicationService.create(new CreateUserCommand(
                request.username(), request.email(), request.phone(), request.fullName(), request.password(),
                request.roleCodes()));
        return UserDtoMapper.toSummary(user);
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('ADMIN')")
    public UserSummaryResponse activate(@PathVariable UUID id) {
        return UserDtoMapper.toSummary(userProfileApplicationService.activate(id));
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('ADMIN')")
    public UserSummaryResponse deactivate(@PathVariable UUID id) {
        return UserDtoMapper.toSummary(userProfileApplicationService.deactivate(id));
    }
}
