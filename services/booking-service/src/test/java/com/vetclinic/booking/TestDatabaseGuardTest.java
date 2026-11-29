package com.vetclinic.booking;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Kiểm tra chốt chặn từ chối database thật và cho qua database test
class TestDatabaseGuardTest {

    @Test
    void refusesRealDatabase() {
        assertThatThrownBy(() -> TestDatabaseGuard.checkUrl("jdbc:postgresql://localhost:5437/booking_db"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("booking_db");
    }

    @Test
    void allowsTestDatabaseAndNoDatabaseAtAll() {
        assertThatCode(() -> TestDatabaseGuard.checkUrl("jdbc:postgresql://localhost:5437/booking_db_test?sslmode=disable"))
                .doesNotThrowAnyException();
        assertThatCode(() -> TestDatabaseGuard.checkUrl(null)).doesNotThrowAnyException();
    }

    @Test
    void refusesNameThatMerelyContainsTest() {
        // Tên chỉ chứa chữ test nhưng không kết thúc bằng _test vẫn bị chặn
        assertThatThrownBy(() -> TestDatabaseGuard.checkUrl("jdbc:postgresql://localhost:5437/booking_db_testing"))
                .isInstanceOf(IllegalStateException.class);
    }
}
