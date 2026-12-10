package com.compression.exception;

public class MissingCompressionMetadataException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public MissingCompressionMetadataException(String message) {
        super(message);
    }
}
