package com.shahbazcom.sales.application.service;

import com.shahbazcom.sales.application.exception.DuplicateResourceException;
import com.shahbazcom.sales.application.exception.ResourceNotFoundException;
import com.shahbazcom.sales.application.exception.UserNotFoundException;
import com.shahbazcom.sales.application.exception.WeakPasswordException;
import com.shahbazcom.sales.domain.model.Role;
import com.shahbazcom.sales.domain.model.User;
import com.shahbazcom.sales.domain.model.enums.UserStatus;
import com.shahbazcom.sales.domain.repository.RoleRepository;
import com.shahbazcom.sales.domain.repository.UserRepository;
import com.shahbazcom.sales.domain.service.PasswordPolicy;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserProfileApplicationService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordPolicy passwordPolicy;

    public UserProfileApplicationService(
            UserRepository userRepository, RoleRepository roleRepository, PasswordPolicy passwordPolicy) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordPolicy = passwordPolicy;
    }

    public User getById(UUID userId) {
        return userRepository.findById(userId).orElseThrow(() -> new UserNotFoundException(userId));
    }

    @Transactional
    public User create(CreateUserCommand command) {
        if (userRepository.existsByUsername(command.username())) {
            throw new DuplicateResourceException("A user with username '" + command.username() + "' already exists.");
        }
        if (userRepository.existsByEmail(command.email())) {
            throw new DuplicateResourceException("A user with email '" + command.email() + "' already exists.");
        }
        if (!passwordPolicy.isComplexEnough(command.password())) {
            throw new WeakPasswordException();
        }
        Set<Role> roles = command.roleCodes().stream()
                .map(code -> roleRepository
                        .findByCode(code)
                        .orElseThrow(() -> new ResourceNotFoundException("No role found with code " + code)))
                .collect(Collectors.toSet());

        User user = new User();
        user.setUsername(command.username());
        user.setEmail(command.email());
        user.setPhone(command.phone());
        user.setFullName(command.fullName());
        user.setPasswordHash(passwordPolicy.hash(command.password()));
        user.setStatus(UserStatus.ACTIVE);
        user.setRoles(roles);
        return userRepository.save(user);
    }

    @Transactional
    public User updateProfile(UUID userId, String fullName, String phone) {
        User user = getById(userId);
        user.setFullName(fullName);
        user.setPhone(phone);
        return userRepository.save(user);
    }

    public Page<User> listUsers(Pageable pageable) {
        return userRepository.findAll(pageable);
    }

    @Transactional
    public User activate(UUID userId) {
        User user = getById(userId);
        user.setStatus(UserStatus.ACTIVE);
        user.setFailedLoginAttempts(0);
        return userRepository.save(user);
    }

    @Transactional
    public User deactivate(UUID userId) {
        User user = getById(userId);
        user.setStatus(UserStatus.DEACTIVATED);
        return userRepository.save(user);
    }
}
