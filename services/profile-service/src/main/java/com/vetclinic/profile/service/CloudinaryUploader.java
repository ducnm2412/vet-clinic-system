package com.vetclinic.profile.service;

import com.vetclinic.profile.exception.PhotoUploadException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;

// Tải ảnh lên Cloudinary bằng upload có ký; chỉ bật khi đủ cấu hình Cloudinary
@Slf4j
@Component
public class CloudinaryUploader {

    private final String cloudName;
    private final String apiKey;
    private final String apiSecret;
    private final RestClient client;

    @Autowired
    public CloudinaryUploader(@Value("${cloudinary.cloud-name:}") String cloudName,
                              @Value("${cloudinary.api-key:}") String apiKey,
                              @Value("${cloudinary.api-secret:}") String apiSecret,
                              @Value("${cloudinary.api-base:https://api.cloudinary.com/v1_1}") String apiBase) {
        this(cloudName, apiKey, apiSecret, RestClient.builder().baseUrl(apiBase).build());
    }

    CloudinaryUploader(String cloudName, String apiKey, String apiSecret, RestClient client) {
        this.cloudName = cloudName == null ? "" : cloudName.trim();
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.apiSecret = apiSecret == null ? "" : apiSecret.trim();
        this.client = client;
    }

    public boolean enabled() {
        return !cloudName.isEmpty() && !apiKey.isEmpty() && !apiSecret.isEmpty();
    }

    // Tải ảnh lên với publicId cố định, ghi đè ảnh cũ và trả URL https mới
    public String upload(String publicId, byte[] bytes) {
        long timestamp = System.currentTimeMillis() / 1000;
        String signature = sign("invalidate=true&overwrite=true&public_id=" + publicId + "&timestamp=" + timestamp);

        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("file", new ByteArrayResource(bytes) {
            @Override
            public String getFilename() {
                return "photo";
            }
        });
        form.add("api_key", apiKey);
        form.add("timestamp", String.valueOf(timestamp));
        form.add("public_id", publicId);
        form.add("overwrite", "true");
        form.add("invalidate", "true");
        form.add("signature", signature);

        try {
            Map<String, Object> body = client.post()
                    .uri("/{cloud}/image/upload", cloudName)
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(form)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
            Object url = body == null ? null : body.get("secure_url");
            if (url == null || url.toString().isBlank()) {
                throw new PhotoUploadException("Cloudinary không trả về URL ảnh", null);
            }
            return url.toString();
        } catch (RestClientException e) {
            // Không ghi thân request vào log vì có chữ ký và khóa
            log.warn("Tải ảnh {} lên Cloudinary thất bại: {}", publicId, e.getMessage());
            throw new PhotoUploadException("Không tải được ảnh lên Cloudinary", e);
        }
    }

    private String sign(String toSign) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-1")
                    .digest((toSign + apiSecret).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-1 không có trong JVM này", e);
        }
    }
}
