import { http } from "./client";

export interface ChatTurn {
  role: "user" | "assistant";
  content: string;
}

export interface ChatReply {
  reply: string;
  // Nguồn câu trả lời của chatbot
  source: "rule" | "ai" | "fallback";
}

// Giới hạn số tin và độ dài tin, khớp chat-service
export const CHAT_MAX_MESSAGES = 20;
export const CHAT_MAX_CHARS = 1000;

export const chatApi = {
  // Trạng thái bật của chatbot và AI
  status: () => http.get<{ enabled: boolean; aiEnabled: boolean }>("/chat/status", true),

  // Gửi hội thoại, kèm token nếu đã đăng nhập
  send: (messages: ChatTurn[]) => http.post<ChatReply>("/chat/messages", { messages }),
};
