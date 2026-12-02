package com.shahbazcom.sales.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.shahbazcom.sales.application.exception.UserNotFoundException;
import com.shahbazcom.sales.domain.model.User;
import com.shahbazcom.sales.domain.model.enums.UserStatus;
import com.shahbazcom.sales.domain.repository.UserRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UserProfileApplicationServiceTest {

    @Mock private UserRepository userRepository;

    private UserProfileApplicationService service;

    @BeforeEach
    void setUp() {
        service = new UserProfileApplicationService(userRepository);
    }

    @Test
    void getByIdThrowsWhenTheUserDoesNotExist() {
        UUID id = UUID.randomUUID();
        when(userRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(id)).isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void activateResetsFailedAttemptsAndSetsStatusActive() {
        UUID id = UUID.randomUUID();
        User user = new User();
        user.setStatus(UserStatus.LOCKED);
        user.setFailedLoginAttempts(5);
        when(userRepository.findById(id)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);

        User result = service.activate(id);

        assertThat(result.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(result.getFailedLoginAttempts()).isZero();
    }

    @Test
    void deactivateSetsStatusDeactivated() {
        UUID id = UUID.randomUUID();
        User user = new User();
        user.setStatus(UserStatus.ACTIVE);
        when(userRepository.findById(id)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);

        User result = service.deactivate(id);

        assertThat(result.getStatus()).isEqualTo(UserStatus.DEACTIVATED);
    }

    @Test
    void updateProfileChangesFullNameAndPhone() {
        UUID id = UUID.randomUUID();
        User user = new User();
        user.setFullName("Old Name");
        when(userRepository.findById(id)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);

        User result = service.updateProfile(id, "New Name", "+1234567890");

        assertThat(result.getFullName()).isEqualTo("New Name");
        assertThat(result.getPhone()).isEqualTo("+1234567890");
    }
}
