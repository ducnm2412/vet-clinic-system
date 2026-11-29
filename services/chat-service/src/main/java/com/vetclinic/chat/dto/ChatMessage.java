package com.vetclinic.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// Một tin nhắn trong hội thoại, frontend giữ lịch sử và gửi kèm mỗi lượt
public record ChatMessage(
        @NotBlank @Pattern(regexp = "user|assistant", message = "role phải là user hoặc assistant") String role,
        // Chặn trần cứng, giới hạn thật được kiểm ở ChatController theo cấu hình
        @NotBlank @Size(max = 4000) String content
) {
    public boolean fromUser() {
        return "user".equals(role);
    }
}
