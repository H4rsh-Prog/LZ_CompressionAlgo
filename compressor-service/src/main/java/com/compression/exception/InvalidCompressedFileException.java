package com.compression.exception;

public class InvalidCompressedFileException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public InvalidCompressedFileException(String message) {
        super(message);
    }
}
