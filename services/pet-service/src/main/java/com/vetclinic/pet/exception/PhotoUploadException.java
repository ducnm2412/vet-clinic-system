package com.vetclinic.pet.exception;

// Lỗi khi không tải được ảnh lên Cloudinary
public class PhotoUploadException extends RuntimeException {

    public PhotoUploadException(String message, Throwable cause) {
        super(message, cause);
    }
}
