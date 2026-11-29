package com.vetclinic.auth.dto;

// Phản hồi chỉ chứa access token, refresh token được gửi qua cookie httpOnly
public record AccessTokenResponse(String accessToken) {
}
