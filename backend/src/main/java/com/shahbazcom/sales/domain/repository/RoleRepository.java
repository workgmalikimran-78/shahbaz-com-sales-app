package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.Role;
import java.util.List;
import java.util.Optional;

public interface RoleRepository {

    Optional<Role> findByCode(String code);

    List<Role> findAll();
}
