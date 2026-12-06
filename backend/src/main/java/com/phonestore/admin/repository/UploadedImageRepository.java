package com.phonestore.admin.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.phonestore.admin.model.UploadedImage;

public interface UploadedImageRepository extends JpaRepository<UploadedImage, Long> {

    Optional<UploadedImage> findByFilename(String filename);

    void deleteByFilename(String filename);
}
