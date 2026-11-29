package com.vetclinic.chat.controller;

import com.vetclinic.chat.config.ChatProperties;
import com.vetclinic.chat.dto.ChatMessage;
import com.vetclinic.chat.dto.ChatRequest;
import com.vetclinic.chat.dto.ChatResponse;
import com.vetclinic.chat.dto.ChatStatusResponse;
import com.vetclinic.chat.security.jwt.AuthenticatedUser;
import com.vetclinic.chat.service.Caller;
import com.vetclinic.chat.service.ChatService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/chat")
public class ChatController {

    private static final String BEARER = "Bearer ";
    private static final int MAX_IP_LENGTH = 45;
    // Nhận dạng chuỗi là địa chỉ IP literal để không phải tra DNS
    private static final Pattern IP_LITERAL =
            Pattern.compile("\\d{1,3}(\\.\\d{1,3}){3}|[0-9A-Fa-f.]*:[0-9A-Fa-f.:]*");

    private final ChatService chatService;
    private final ChatProperties properties;
    private final int trustedProxyHops;

    // trustedProxyHops là số proxy tin cậy đứng trước service, mặc định 1 là chỉ có api-gateway
    public ChatController(ChatService chatService, ChatProperties properties,
                          @Value("${app.chat.rate-limit.trusted-proxy-hops:1}") int trustedProxyHops) {
        this.chatService = chatService;
        this.properties = properties;
        this.trustedProxyHops = Math.max(0, trustedProxyHops);
    }

    // Cho frontend biết có hiện nút chat không và Gemini đã được cấu hình chưa
    @GetMapping("/status")
    public ChatStatusResponse status() {
        return new ChatStatusResponse(true, chatService.isAiEnabled());
    }

    @PostMapping("/messages")
    public ChatResponse send(@Valid @RequestBody ChatRequest request, Authentication authentication,
                             HttpServletRequest http) {
        List<ChatMessage> messages = request.messages();
        validate(messages);
        return chatService.reply(messages, callerOf(authentication, http));
    }

    private void validate(List<ChatMessage> messages) {
        if (!messages.get(messages.size() - 1).fromUser()) {
            throw new IllegalArgumentException("Tin nhắn cuối cùng phải là của khách.");
        }
        int maxChars = properties.maxMessageChars();
        for (ChatMessage message : messages) {
            if (message.content().length() > maxChars) {
                throw new IllegalArgumentException("Mỗi tin nhắn tối đa " + maxChars + " ký tự.");
            }
        }
    }

    private Caller callerOf(Authentication authentication, HttpServletRequest http) {
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            String header = http.getHeader(HttpHeaders.AUTHORIZATION);
            String token = header != null && header.startsWith(BEARER) ? header.substring(BEARER.length()) : null;
            return Caller.user(user.userId().toString(), token);
        }
        return Caller.guest(clientIp(http.getHeader("X-Forwarded-For"), http.getRemoteAddr(), trustedProxyHops));
    }

    // Lấy IP khách làm khoá hạn mức, chỉ tin X-Forwarded-For khi bên gọi là địa chỉ nội bộ
    static String clientIp(String forwarded, String remoteAddr, int trustedProxyHops) {
        String ip = remoteAddr == null ? "" : remoteAddr.trim();
        String[] hops = forwarded == null ? new String[0] : forwarded.split(",");
        if (hops.length > 0 && isInternalPeer(ip)) { // tránh lỗi khi header chỉ có dấu phẩy
            int index = trustedProxyHops <= 0 ? 0 : Math.max(0, hops.length - trustedProxyHops);
            String candidate = hops[index].trim();
            if (!candidate.isEmpty()) {
                ip = candidate;
            }
        }
        return ip.length() > MAX_IP_LENGTH ? ip.substring(0, MAX_IP_LENGTH) : ip;
    }

    // Kiểm tra IP là loopback hoặc thuộc dải IPv4 riêng, không tra DNS
    static boolean isInternalPeer(String remoteAddr) {
        if (remoteAddr == null || remoteAddr.isEmpty() || !IP_LITERAL.matcher(remoteAddr).matches()) {
            return false;
        }
        try {
            InetAddress address = InetAddress.getByName(remoteAddr);
            return address.isLoopbackAddress() || address.isSiteLocalAddress();
        } catch (UnknownHostException e) {
            return false;
        }
    }
}
