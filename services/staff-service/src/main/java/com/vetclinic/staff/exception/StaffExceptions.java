package com.vetclinic.staff.exception;

// Các lỗi nghiệp vụ của staff-service
public final class StaffExceptions {

    private StaffExceptions() {
    }

    // Lỗi không tìm thấy, trả về 404
    public static class NotFoundException extends RuntimeException {
        public NotFoundException(String message) {
            super(message);
        }
    }

    // Lỗi trạng thái không hợp lệ, trả về 409
    public static class InvalidStateException extends RuntimeException {
        public InvalidStateException(String message) {
            super(message);
        }
    }

    // Lỗi tham số sai, trả về 400
    public static class InvalidRequestException extends RuntimeException {
        public InvalidRequestException(String message) {
            super(message);
        }
    }
}
