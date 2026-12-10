package com.compression.exception;

public class ByteLengthOverflowException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public ByteLengthOverflowException() {
        super("Byte Length Overflow");
    }

    public ByteLengthOverflowException(String message) {
        super(message);
    }

    public ByteLengthOverflowException(String message, Throwable cause) {
        super(message, cause);
    }
}
