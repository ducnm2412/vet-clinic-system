package com.vetclinic.pet.exception;

// Không gọi được booking-service để xác nhận lịch hẹn, trả 503
public class BookingUnavailableException extends RuntimeException {

    public BookingUnavailableException(String message) {
        super(message);
    }
}
