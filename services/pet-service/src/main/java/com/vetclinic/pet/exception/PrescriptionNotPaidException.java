package com.vetclinic.pet.exception;

// Đơn thuốc chưa thanh toán thì không giao thuốc, trả 409
public class PrescriptionNotPaidException extends RuntimeException {

    public PrescriptionNotPaidException(String message) {
        super(message);
    }
}
