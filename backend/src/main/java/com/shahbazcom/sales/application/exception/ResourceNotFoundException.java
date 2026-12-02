package com.shahbazcom.sales.application.exception;

import java.util.UUID;

public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String entityName, UUID id) {
        super("No " + entityName + " found with id " + id);
    }

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
