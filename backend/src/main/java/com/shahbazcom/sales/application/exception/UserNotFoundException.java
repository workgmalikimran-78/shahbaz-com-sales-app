package com.shahbazcom.sales.application.exception;

import java.util.UUID;

public class UserNotFoundException extends RuntimeException {

    public UserNotFoundException(UUID userId) {
        super("No user found with id " + userId);
    }
}
