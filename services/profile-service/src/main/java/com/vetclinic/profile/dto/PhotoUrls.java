package com.vetclinic.profile.dto;

import java.util.UUID;

// Dựng URL ảnh: ưu tiên URL Cloudinary, không có thì URL ảnh trên đĩa kèm phiên bản
public final class PhotoUrls {

    public static final String PETS = "pets";
    public static final String DOCTORS = "doctors";
    public static final String STAFF = "staff";
    public static final String CUSTOMERS = "customers";

    private PhotoUrls() {
    }

    // Trả URL Cloudinary nếu đã lưu, không thì URL ảnh trên đĩa hoặc null
    public static String resolve(String storedUrl, String kind, UUID id, int version) {
        return storedUrl != null && !storedUrl.isBlank() ? storedUrl : of(kind, id, version);
    }

    public static String of(String kind, UUID id, int version) {
        return version > 0 ? "/profile/photos/" + kind + "/" + id + "?v=" + version : null;
    }
}
