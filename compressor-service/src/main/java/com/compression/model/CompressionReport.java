package com.compression.model;

import java.io.Serializable;

import lombok.Data;

@Data
public class CompressionReport implements Serializable {
    private final long originalByteSize;
    private final long compressedByteSize;
    private final double compressionRatio;
    private final double percentCompressed;
}
