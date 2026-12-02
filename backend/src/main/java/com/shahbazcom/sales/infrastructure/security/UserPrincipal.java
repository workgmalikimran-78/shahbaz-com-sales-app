package com.shahbazcom.sales.infrastructure.security;

import com.shahbazcom.sales.domain.model.Permission;
import com.shahbazcom.sales.domain.model.Role;
import com.shahbazcom.sales.domain.model.User;
import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Exposes both role-based authorities ("ROLE_<code>") and permission-code authorities
 * (e.g. "CUSTOMER:READ") so controllers can use either @PreAuthorize("hasRole(...)") or
 * @PreAuthorize("hasAuthority(...)") depending on which is more precise for a given endpoint.
 */
public class UserPrincipal implements UserDetails {

    private final User user;

    public UserPrincipal(User user) {
        this.user = user;
    }

    public User getUser() {
        return user;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        Set<Role> roles = user.getRoles();
        return Stream.concat(
                        roles.stream().map(role -> "ROLE_" + role.getCode()),
                        roles.stream()
                                .flatMap(role -> role.getPermissions().stream())
                                .map(Permission::getCode))
                .distinct()
                .map(SimpleGrantedAuthority::new)
                .collect(Collectors.toSet());
    }

    @Override
    public String getPassword() {
        return user.getPasswordHash();
    }

    @Override
    public String getUsername() {
        return user.getUsername();
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return user.isActive();
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return user.isActive();
    }
}
