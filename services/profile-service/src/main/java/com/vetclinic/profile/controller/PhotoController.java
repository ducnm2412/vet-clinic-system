package com.vetclinic.profile.controller;

import com.vetclinic.profile.dto.PhotoUrls;
import com.vetclinic.profile.service.PhotoStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.UUID;

// Trả ảnh đại diện; phân quyền theo path nằm ở SecurityConfig
@RestController
@RequiredArgsConstructor
public class PhotoController {

    private final PhotoStorageService photoStorageService;

    @GetMapping("/profile/photos/{kind}/{id}")
    public ResponseEntity<Resource> getPhoto(@PathVariable String kind, @PathVariable UUID id) {
        PhotoStorageService.StoredPhoto photo = photoStorageService.load(kind, id);

        // URL ảnh có kèm phiên bản nên cho phép cache lâu
        boolean isPublic = PhotoUrls.DOCTORS.equals(kind) || PhotoUrls.STAFF.equals(kind);
        CacheControl cache = CacheControl.maxAge(Duration.ofDays(30));
        cache = isPublic ? cache.cachePublic() : cache.cachePrivate();

        return ResponseEntity.ok()
                .contentType(photo.mediaType())
                .cacheControl(cache)
                .body(photo.resource());
    }
}
