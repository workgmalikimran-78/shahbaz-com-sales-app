package com.shahbazcom.sales.infrastructure.security;

import com.shahbazcom.sales.domain.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Re-loads the user (and current roles/permissions) from the database on every request
 * rather than trusting only what was embedded in the JWT at issuance time. This is a
 * deliberate Phase 1 trade-off: a small per-request DB read, in exchange for role changes
 * and account deactivation taking effect immediately instead of only after token expiry.
 */
@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return userRepository
                .findByUsername(username)
                .map(UserPrincipal::new)
                .orElseThrow(() -> new UsernameNotFoundException("No user found with username " + username));
    }
}
