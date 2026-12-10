package com.compression.exception;

public class VarIntegerOverflowException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public VarIntegerOverflowException(String message) {
        super(message);
    }

    public VarIntegerOverflowException(String message, Throwable cause) {
        super(message, cause);
    }
}
