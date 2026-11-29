package com.vetclinic.chat.service;

// Thông tin người đang chat: khoá hạn mức, đã đăng nhập chưa và token gốc
public record Caller(String rateKey, boolean loggedIn, String bearerToken) {

    public static Caller guest(String ip) {
        return new Caller("ip:" + ip, false, null);
    }

    public static Caller user(String userId, String bearerToken) {
        return new Caller("user:" + userId, true, bearerToken);
    }
}
