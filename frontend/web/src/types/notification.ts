// Một thông báo trong ứng dụng
export interface AppNotification {
  id: string;
  // Loại sự kiện gốc của thông báo
  type: string;
  title: string;
  message: string;
  // Đường dẫn trang đích, có thể null
  link: string | null;
  read: boolean;
  createdAt: string;
}

export interface NotificationList {
  items: AppNotification[];
  // Tổng số thông báo chưa đọc
  unreadCount: number;
}
