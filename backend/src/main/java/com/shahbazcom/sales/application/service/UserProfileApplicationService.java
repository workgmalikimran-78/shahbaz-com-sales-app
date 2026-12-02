package com.shahbazcom.sales.application.service;

import com.shahbazcom.sales.application.exception.UserNotFoundException;
import com.shahbazcom.sales.domain.model.User;
import com.shahbazcom.sales.domain.model.enums.UserStatus;
import com.shahbazcom.sales.domain.repository.UserRepository;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserProfileApplicationService {

    private final UserRepository userRepository;

    public UserProfileApplicationService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public User getById(UUID userId) {
        return userRepository.findById(userId).orElseThrow(() -> new UserNotFoundException(userId));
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
