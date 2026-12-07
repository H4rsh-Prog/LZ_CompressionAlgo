package com.compression.service;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.Objects;

import org.springframework.stereotype.Service;

import com.compression.model.CompressionReport;

@Service
public class CompressionReportService {

    public CompressionReport report(File inputFile) throws IOException {
        Objects.requireNonNull(inputFile, "Input file must not be null");
        if (!inputFile.exists()) {
            throw new FileNotFoundException("Input file does not exist: " + inputFile);
        }
        if (!inputFile.isFile()) {
            throw new IOException("Input path is not a file: " + inputFile);
        }

        FileHandlingService fileHandler = new FileHandlingService();
        byte[] originalBytes = fileHandler.readFileByte(inputFile);

        DriverService driver = new DriverService(
                fileHandler,
                new DictionaryService(),
                new CompressionService());
        byte[] compressedBytes = driver.compressFileSinglePhase(inputFile);

        return generateCompressionReport(originalBytes, compressedBytes);
    }

    public CompressionReport generateCompressionReport(byte[] originalBytes, byte[] compressedBytes) {
        Objects.requireNonNull(originalBytes, "Original bytes must not be null");
        Objects.requireNonNull(compressedBytes, "Compressed bytes must not be null");

        long originalByteSize = originalBytes.length;
        long compressedByteSize = compressedBytes.length;

        double compressionRatio = 0.0;
        double percentCompressed = 0.0;
        if (originalByteSize > 0) {
            compressionRatio = (double) compressedByteSize / originalByteSize;
            percentCompressed = (1.0 - compressionRatio) * 100.0;
        }

        return new CompressionReport(originalByteSize, compressedByteSize, compressionRatio, percentCompressed);
    }
}
