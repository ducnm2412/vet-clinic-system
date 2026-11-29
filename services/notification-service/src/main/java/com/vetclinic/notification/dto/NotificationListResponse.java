package com.vetclinic.notification.dto;

import java.util.List;

// Danh sách thông báo mới nhất kèm tổng số chưa đọc
public record NotificationListResponse(List<NotificationResponse> items, long unreadCount) {
}
