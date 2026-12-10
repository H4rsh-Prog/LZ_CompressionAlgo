package com.compression.exception;

public class MalformedVarIntegerException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public MalformedVarIntegerException(String message) {
        super(message);
    }
}
