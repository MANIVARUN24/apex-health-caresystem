package com.apexcare.billing.exception;

public class InvalidBillOperationException extends RuntimeException {

    public InvalidBillOperationException(String message) {
        super(message);
    }
}
