package com.vetclinic.pet;

import org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent;
import org.springframework.boot.context.event.ApplicationPreparedEvent;
import org.springframework.context.ApplicationEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.core.env.Environment;

// Chặn test chạy vào database thật, tên database phải kết thúc bằng _test
// Kiểm tra trước khi Spring mở kết nối, áp dụng cho mọi @SpringBootTest
public class TestDatabaseGuard implements ApplicationListener<ApplicationEvent> {

    @Override
    public void onApplicationEvent(ApplicationEvent event) {
        if (event instanceof ApplicationEnvironmentPreparedEvent e) {
            check(e.getEnvironment());
        } else if (event instanceof ApplicationPreparedEvent e) {
            check(e.getApplicationContext().getEnvironment());
        }
    }

    private static void check(Environment environment) {
        checkUrl(environment.getProperty("spring.datasource.url"));
    }

    // Kiểm tra URL database, null nghĩa là test không dùng database
    static void checkUrl(String url) {
        if (url == null || url.isBlank()) {
            return;
        }
        String database = url.replaceAll("[?;].*$", "");
        database = database.substring(database.lastIndexOf('/') + 1);
        if (!database.endsWith("_test")) {
            throw new IllegalStateException(
                    "TU CHOI CHAY TEST: dang tro vao database '" + database + "'. Test cua du an nay"
                            + " co the xoa sach du lieu (VD-12), nen chi chay voi database ket thuc bang"
                            + " '_test'. Vi du: DB_NAME=pet_db_test. Tao database test:"
                            + " bash scripts/create-test-databases.sh");
        }
    }
}
