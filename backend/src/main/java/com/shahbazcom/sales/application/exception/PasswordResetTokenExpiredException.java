package com.shahbazcom.sales.application.exception;

public class PasswordResetTokenExpiredException extends RuntimeException {

    public PasswordResetTokenExpiredException() {
        super("Password reset token is invalid, expired, or has already been used.");
    }
}
