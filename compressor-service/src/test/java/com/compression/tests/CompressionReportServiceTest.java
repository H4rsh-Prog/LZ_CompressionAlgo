package com.compression.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.File;
import java.io.FileNotFoundException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.compression.model.CompressionReport;
import com.compression.service.CompressionReportService;
import com.compression.service.CompressionService;
import com.compression.service.DictionaryService;
import com.compression.service.DriverService;
import com.compression.service.FileHandlingService;

class CompressionReportServiceTest {

    private static final double DELTA = 0.000001;

    @TempDir
    Path tempDirectory;
    
    DriverService driver;
	FileHandlingService file;
	DictionaryService dictionary;
	CompressionService compress;
	
	@BeforeEach
	public void setUp() {
		this.file = new FileHandlingService();
		this.compress = new CompressionService();
		this.dictionary = new DictionaryService();
		this.driver = new DriverService(file, dictionary, compress);
	}

    @Test
    void reportsCorrectSizesRatioAndSavingsForSmallInput() throws Exception {
        Path inputPath = tempDirectory.resolve("small-input.txt");
        Files.writeString(inputPath, "AAAAAAAAAAAA");

        byte[] bytes = file.readFileByte(inputPath.toFile());
        byte[] compressed = driver.compressFileSinglePhase(inputPath.toFile());

        CompressionReport report = new CompressionReportService().generateCompressionReport(bytes, compressed);

        assertEquals(12L, report.getOriginalByteSize(), "Original size should come from the input file");
        assertEquals(report.getCompressedByteSize(),
                new File(inputPath.toFile().getAbsolutePath() + "_dir\\small-input.txt.compressed").length(),
                "Compressed size should come from the generated compressed file");

        double expectedRatio = (double) report.getCompressedByteSize() / report.getOriginalByteSize();
        double expectedPercentSaved = (1.0 - expectedRatio) * 100.0;
        assertEquals(expectedRatio, report.getCompressionRatio(), DELTA);
        assertEquals(expectedPercentSaved, report.getPercentCompressed(), DELTA);
    }

    @Test
    void returnsZeroValuesForEmptyFileWithoutDivisionByZero() throws Exception {
        Path inputPath = tempDirectory.resolve("empty.txt");
        Files.createFile(inputPath);

        byte[] bytes = file.readFileByte(inputPath.toFile());
        byte[] compressed = driver.compressFileSinglePhase(inputPath.toFile());

        CompressionReport report = new CompressionReportService().generateCompressionReport(bytes, compressed);

        assertEquals(0L, report.getOriginalByteSize());
        assertEquals(0L, report.getCompressedByteSize());
        assertEquals(0.0, report.getCompressionRatio(), DELTA);
        assertEquals(0.0, report.getPercentCompressed(), DELTA);
    }

    @Test
    void rejectsMissingInputPath() {
        File missingFile = tempDirectory.resolve("missing.txt").toFile();

        assertThrows(FileNotFoundException.class,
                () -> new CompressionReportService().report(missingFile));
    }
}
