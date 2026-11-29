package com.vetclinic.booking.domain;

public enum SlotStatus {
    AVAILABLE,
    BOOKED,
    CANCELLED,
    // Slot bị chặn vì bác sĩ bị khoá tài khoản, mở khoá thì trở lại AVAILABLE
    BLOCKED
}
