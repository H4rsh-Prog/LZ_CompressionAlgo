package com.compression.exception;

public class MalformedEscapeSequenceException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public MalformedEscapeSequenceException(String message) {
        super(message);
    }
}
