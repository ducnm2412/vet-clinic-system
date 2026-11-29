package com.vetclinic.profile.exception;

// Lỗi khi không đẩy được ảnh lên Cloudinary
public class PhotoUploadException extends RuntimeException {

    public PhotoUploadException(String message, Throwable cause) {
        super(message, cause);
    }
}
