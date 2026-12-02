package com.shahbazcom.sales.application.exception;

public class WeakPasswordException extends RuntimeException {

    public WeakPasswordException() {
        super("Password does not meet the minimum complexity requirements (8+ characters, at least one letter and one digit).");
    }
}
