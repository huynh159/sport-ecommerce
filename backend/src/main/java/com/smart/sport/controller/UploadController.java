package com.smart.sport.controller;

import com.smart.sport.exception.ApiException;
import com.smart.sport.integration.ImageStorage.StoredImage;
import com.smart.sport.integration.ImageStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/upload")
public class UploadController {

    private static final Logger log = LoggerFactory.getLogger(UploadController.class);

    private final ImageStorage storage;

    public UploadController(ImageStorage storage) {
        this.storage = storage;
    }

    @PostMapping("/image")
    StoredImage upload(@RequestParam(required = false) MultipartFile image) {
        if (image == null || image.isEmpty()) {
            throw new ApiException(400, "Không có file được upload");
        }
        try {
            return storage.upload(image.getBytes());
        } catch (Exception e) {
            log.error("Upload anh that bai", e);
            throw new ApiException(500, "Upload ảnh thất bại");
        }
    }
}
