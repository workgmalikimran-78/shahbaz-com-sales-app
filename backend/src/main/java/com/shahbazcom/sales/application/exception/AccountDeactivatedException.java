package com.shahbazcom.sales.application.exception;

public class AccountDeactivatedException extends RuntimeException {

    public AccountDeactivatedException() {
        super("This account is deactivated or locked.");
    }
}
