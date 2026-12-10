package com.compression.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.compression.exception.InvalidCompressedFileException;
import com.compression.exception.MalformedEscapeSequenceException;
import com.compression.exception.MalformedVarIntegerException;
import com.compression.exception.MissingCompressionMetadataException;
import com.compression.exception.VarIntegerOverflowException;
import com.compression.model.ByteArrayWrapper;
import com.compression.service.CompressionService;
import com.compression.service.DictionaryService;
import com.compression.service.DriverService;
import com.compression.service.FileHandlingService;
import com.compression.service.VarIntegerBytes;

class ExceptionHandlingTest {

    @TempDir
    Path tempDirectory;

    @Test
    void rejectsNullCompressionArgumentsAtMethodEntry() {
        CompressionService compressionService = new CompressionService();
        ArrayList<ByteArrayWrapper> dictionary = new ArrayList<>();

        NullPointerException arrayForRemoval = assertThrows(NullPointerException.class,
                () -> compressionService.removeUnusedBytes(null, dictionary));
        assertEquals("prmv_byteArr must not be null", arrayForRemoval.getMessage());

        NullPointerException listForRemoval = assertThrows(NullPointerException.class,
                () -> compressionService.removeUnusedBytes(new byte[] {1}, null));
        assertEquals("sortedBytes must not be null", listForRemoval.getMessage());

        NullPointerException arrayForCompression = assertThrows(NullPointerException.class,
                () -> compressionService.startCompression(null, dictionary));
        assertEquals("prmv_byteArr must not be null", arrayForCompression.getMessage());

        NullPointerException listForCompression = assertThrows(NullPointerException.class,
                () -> compressionService.startCompression(new byte[] {1}, null));
        assertEquals("sortedBytes must not be null", listForCompression.getMessage());
    }

    @Test
    void rejectsNegativeVarInteger() {
        assertThrows(VarIntegerOverflowException.class, () -> VarIntegerBytes.encode(-1));
    }

    @Test
    void rejectsMalformedAndOverflowingVarIntegers() {
        assertThrows(MalformedVarIntegerException.class,
                () -> VarIntegerBytes.decode(new byte[] {(byte) 0x80}));
        assertThrows(VarIntegerOverflowException.class,
                () -> VarIntegerBytes.decode(new byte[] {(byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, 0x7F}));
    }

    @Test
    void rejectsMalformedEscapeSequences() {
        CompressionService compressionService = new CompressionService();

        assertThrows(MalformedEscapeSequenceException.class,
                () -> compressionService.unescapeMarkerBytes(new ByteArrayWrapper(new byte[] {(byte) 0x7E})));
        assertThrows(MalformedEscapeSequenceException.class,
                () -> compressionService.unescapeMarkerBytes(new ByteArrayWrapper(new byte[] {(byte) 0x7E, 0x02})));
    }

    @Test
    void rejectsInvalidCompressedFilename() throws Exception {
        Path input = tempDirectory.resolve("input.txt");
        Files.write(input, new byte[] {1, 2, 3});

        DriverService driver = new DriverService(
                new FileHandlingService(), new DictionaryService(), new CompressionService());

        assertThrows(InvalidCompressedFileException.class,
                () -> driver.decompressFileSinglePhase(input.toFile()));
    }

    @Test
    void rejectsMissingCompressionMetadata() throws Exception {
        Path input = tempDirectory.resolve("input.compressed");
        Files.write(input, new byte[] {1, 2, 3});

        DriverService driver = new DriverService(
                new FileHandlingService(), new DictionaryService(), new CompressionService());

        assertThrows(MissingCompressionMetadataException.class,
                () -> driver.decompressFileSinglePhase(input.toFile()));
    }
}
