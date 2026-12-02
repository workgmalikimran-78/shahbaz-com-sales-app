package com.shahbazcom.sales.application.service;

import com.shahbazcom.sales.domain.model.User;

public record AuthResult(User user, TokenPair tokens) {}
