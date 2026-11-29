package com.vetclinic.chat.dto;

// Trạng thái chatbot: có hiện nút chat không và đã bật AI chưa
public record ChatStatusResponse(boolean enabled, boolean aiEnabled) {
}
