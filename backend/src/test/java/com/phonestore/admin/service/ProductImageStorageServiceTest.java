package com.phonestore.admin.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

class ProductImageStorageServiceTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void storesValidPngUnderGeneratedNameAndReturnsPublicUrl() throws Exception {
        ProductImageStorageService storage = new ProductImageStorageService(
                temporaryDirectory.resolve("images").toString());
        MockMultipartFile image = new MockMultipartFile(
                "image", "phone.png", "image/png", createPng());

        ProductImageStorageService.StoredImage stored = storage.store(image);

        assertTrue(stored.imageUrl().matches("/api/uploads/images/[0-9a-f-]{36}\\.png"));
        assertTrue(Files.isRegularFile(stored.path()));
        try (Stream<Path> files = Files.list(temporaryDirectory.resolve("images"))) {
            assertEquals(1, files.count());
        }
    }

    @Test
    void rejectsUnsupportedFilesAndOversizedImages() throws Exception {
        ProductImageStorageService storage = new ProductImageStorageService(
                temporaryDirectory.resolve("images").toString());
        MockMultipartFile textFile = new MockMultipartFile(
                "image", "phone.txt", "text/plain", "not an image".getBytes());
        MockMultipartFile oversizedImage = new MockMultipartFile(
                "image", "large.png", "image/png", new byte[5 * 1024 * 1024 + 1]);

        assertThrows(ResponseStatusException.class, () -> storage.store(textFile));
        ResponseStatusException sizeError = assertThrows(
                ResponseStatusException.class, () -> storage.store(oversizedImage));
        assertEquals(413, sizeError.getStatusCode().value());
        try (Stream<Path> files = Files.list(temporaryDirectory.resolve("images"))) {
            assertFalse(files.findAny().isPresent());
        }
    }

    @Test
    void deletesAnUploadedFile() throws Exception {
        ProductImageStorageService storage = new ProductImageStorageService(
                temporaryDirectory.resolve("images").toString());
        ProductImageStorageService.StoredImage stored = storage.store(new MockMultipartFile(
                "image", "phone.png", "image/png", createPng()));

        storage.delete(stored);

        assertFalse(Files.exists(stored.path()));
    }

    private byte[] createPng() throws Exception {
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }
}
