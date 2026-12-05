package com.shahbazcom.sales.application.service;

import java.util.Set;

public record CreateUserCommand(
        String username, String email, String phone, String fullName, String password, Set<String> roleCodes) {}
