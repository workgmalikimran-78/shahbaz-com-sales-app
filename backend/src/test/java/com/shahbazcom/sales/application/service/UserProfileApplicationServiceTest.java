package com.shahbazcom.sales.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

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
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UserProfileApplicationServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private PasswordPolicy passwordPolicy;

    private UserProfileApplicationService service;

    @BeforeEach
    void setUp() {
        service = new UserProfileApplicationService(userRepository, roleRepository, passwordPolicy);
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

    @Test
    void createSavesAUserWithHashedPasswordAndResolvedRoles() {
        Role salesmanRole = new Role();
        salesmanRole.setCode("SALESMAN");
        when(userRepository.existsByUsername("jdoe")).thenReturn(false);
        when(userRepository.existsByEmail("jdoe@example.com")).thenReturn(false);
        when(passwordPolicy.isComplexEnough("Password123")).thenReturn(true);
        when(passwordPolicy.hash("Password123")).thenReturn("hashed-password");
        when(roleRepository.findByCode("SALESMAN")).thenReturn(Optional.of(salesmanRole));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User result = service.create(new CreateUserCommand(
                "jdoe", "jdoe@example.com", "+1234567890", "Jane Doe", "Password123", Set.of("SALESMAN")));

        assertThat(result.getUsername()).isEqualTo("jdoe");
        assertThat(result.getPasswordHash()).isEqualTo("hashed-password");
        assertThat(result.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(result.getRoles()).containsExactly(salesmanRole);
    }

    @Test
    void createRejectsADuplicateUsername() {
        when(userRepository.existsByUsername("jdoe")).thenReturn(true);

        assertThatThrownBy(() -> service.create(
                        new CreateUserCommand("jdoe", "jdoe@example.com", null, "Jane Doe", "Password123", Set.of("SALESMAN"))))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void createRejectsADuplicateEmail() {
        when(userRepository.existsByUsername("jdoe")).thenReturn(false);
        when(userRepository.existsByEmail("jdoe@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.create(
                        new CreateUserCommand("jdoe", "jdoe@example.com", null, "Jane Doe", "Password123", Set.of("SALESMAN"))))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void createRejectsAWeakPassword() {
        when(userRepository.existsByUsername("jdoe")).thenReturn(false);
        when(userRepository.existsByEmail("jdoe@example.com")).thenReturn(false);
        when(passwordPolicy.isComplexEnough("weak")).thenReturn(false);

        assertThatThrownBy(() -> service.create(
                        new CreateUserCommand("jdoe", "jdoe@example.com", null, "Jane Doe", "weak", Set.of("SALESMAN"))))
                .isInstanceOf(WeakPasswordException.class);
    }

    @Test
    void createRejectsAnUnknownRoleCode() {
        when(userRepository.existsByUsername("jdoe")).thenReturn(false);
        when(userRepository.existsByEmail("jdoe@example.com")).thenReturn(false);
        when(passwordPolicy.isComplexEnough("Password123")).thenReturn(true);
        when(roleRepository.findByCode("NOT_A_ROLE")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(new CreateUserCommand(
                        "jdoe", "jdoe@example.com", null, "Jane Doe", "Password123", Set.of("NOT_A_ROLE"))))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
