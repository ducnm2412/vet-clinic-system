package com.vetclinic.pet.exception;

// Thú cưng đã có bệnh án thì không cho xóa hồ sơ, trả 409
public class PetHasMedicalRecordsException extends RuntimeException {

    public PetHasMedicalRecordsException(String message) {
        super(message);
    }
}
