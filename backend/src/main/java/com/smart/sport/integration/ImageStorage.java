package com.smart.sport.integration;

import com.cloudinary.Cloudinary;
import com.cloudinary.Transformation;
import java.io.IOException;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Luu anh tren Cloudinary. */
@Component
public class ImageStorage {

    private final Cloudinary cloudinary;

    public ImageStorage(@Value("${CLOUDINARY_CLOUD_NAME:}") String cloudName,
                        @Value("${CLOUDINARY_API_KEY:}") String apiKey,
                        @Value("${CLOUDINARY_API_SECRET:}") String apiSecret) {
        cloudinary = new Cloudinary(Map.of("cloud_name", cloudName, "api_key", apiKey, "api_secret", apiSecret,
                "secure", true));
    }

    public record StoredImage(String url, String publicId) {
    }

    public StoredImage upload(byte[] content) throws IOException {
        Map<?, ?> result = cloudinary.uploader().upload(content, Map.of(
                "folder", "smart-sport",
                "resource_type", "image",
                "transformation", new Transformation<>().quality("auto").fetchFormat("auto")));
        return new StoredImage((String) result.get("secure_url"), (String) result.get("public_id"));
    }
}
