package com.phonestore.admin.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.phonestore.admin.model.UploadedImage;
import com.phonestore.admin.repository.UploadedImageRepository;

@Service
public class ProductImageStorageService {

    private static final long MAX_IMAGE_SIZE_BYTES = 5 * 1024 * 1024;
    private static final long MAX_PIXEL_COUNT = 20_000_000;
    private static final int MAX_IMAGE_DIMENSION = 12_000;
    private static final String PUBLIC_URL_PREFIX = "/api/uploads/images/";

    private final Path uploadDirectory;
    private final UploadedImageRepository uploadedImageRepository;

    public ProductImageStorageService(String uploadDirectory) {
        this(uploadDirectory, null);
    }

    @Autowired
    public ProductImageStorageService(
            @Value("${phonestore.upload.image-directory:uploads/images}") String uploadDirectory,
            UploadedImageRepository uploadedImageRepository) {
        this.uploadDirectory = Path.of(uploadDirectory).toAbsolutePath().normalize();
        this.uploadedImageRepository = uploadedImageRepository;
        try {
            Files.createDirectories(this.uploadDirectory);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not create the product image directory.", exception);
        }
    }

    @Transactional
    public StoredImage store(MultipartFile image) {
        if (image == null || image.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an image file.");
        }
        if (image.getSize() > MAX_IMAGE_SIZE_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Image files must be 5 MB or smaller.");
        }

        byte[] bytes;
        try {
            bytes = image.getBytes();
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read the selected image.", exception);
        }

        String extension = validateImage(bytes);
        String contentType = extension.equals("jpg") ? "image/jpeg" : "image/png";
        String filename = UUID.randomUUID() + "." + extension;
        Path destination = uploadDirectory.resolve(filename).normalize();
        if (!destination.getParent().equals(uploadDirectory)) {
            throw new IllegalStateException("Generated image path is outside the upload directory.");
        }

        try {
            Files.write(destination, bytes);
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not save the image file.", exception);
        }

        if (uploadedImageRepository != null) {
            uploadedImageRepository.save(new UploadedImage(filename, contentType, bytes));
        }

        return new StoredImage(PUBLIC_URL_PREFIX + filename, destination);
    }

    @Transactional(readOnly = true)
    public Optional<LoadedImage> load(String filename) {
        if (filename == null || filename.isBlank() || filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
            return Optional.empty();
        }

        if (uploadedImageRepository != null) {
            Optional<UploadedImage> fromDb = uploadedImageRepository.findByFilename(filename);
            if (fromDb.isPresent()) {
                UploadedImage image = fromDb.get();
                return Optional.of(new LoadedImage(image.getData(), image.getContentType()));
            }
        }

        Path candidate = uploadDirectory.resolve(filename).normalize();
        if (!candidate.getParent().equals(uploadDirectory) || !Files.isRegularFile(candidate)) {
            return Optional.empty();
        }

        try {
            String lower = filename.toLowerCase(Locale.ROOT);
            String contentType = lower.endsWith(".png") ? "image/png" : "image/jpeg";
            return Optional.of(new LoadedImage(Files.readAllBytes(candidate), contentType));
        } catch (IOException exception) {
            return Optional.empty();
        }
    }

    public String getResourceLocation() {
        return uploadDirectory.toUri().toString();
    }

    @Transactional
    public void delete(StoredImage image) throws IOException {
        Files.deleteIfExists(image.path());
        if (uploadedImageRepository != null && image.path() != null) {
            uploadedImageRepository.deleteByFilename(image.path().getFileName().toString());
        }
    }

    private String validateImage(byte[] bytes) {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (input == null) {
                throw invalidImage();
            }

            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw invalidImage();
            }

            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!format.equals("jpeg") && !format.equals("png")) {
                    throw invalidImage();
                }

                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0
                        || width > MAX_IMAGE_DIMENSION
                        || height > MAX_IMAGE_DIMENSION
                        || (long) width * height > MAX_PIXEL_COUNT) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST, "Image dimensions must not exceed 20 megapixels.");
                }
                reader.read(0);
                return format.equals("jpeg") ? "jpg" : "png";
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The selected file is not a valid JPEG or PNG image.", exception);
        }
    }

    private ResponseStatusException invalidImage() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a valid JPEG or PNG image.");
    }

    public record StoredImage(String imageUrl, Path path) {
    }

    public record LoadedImage(byte[] data, String contentType) {
    }
}
