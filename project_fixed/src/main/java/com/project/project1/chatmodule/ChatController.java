package com.project.project1.chatmodule;



import java.security.Principal;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;

/**
 * STOMP (WebSocket) side.
 *   Client send karta hai   -> /app/chat.send
 *   Client subscribe karta  -> /user/queue/chat     (naye messages)
 *                              /user/queue/errors   (error messages)
 */
@Controller
public class ChatController {

    @Autowired private ChatService chatService;
    @Autowired private SimpMessagingTemplate messagingTemplate;

    @MessageMapping("/chat.send")
    public void send(@Payload ChatSendRequest req, Principal principal) {
        // principal = JWT se bana user (WebSocketConfig ke CONNECT interceptor ne set kiya), name = email
        String senderEmail = principal != null ? principal.getName() : null;
        ChatCollection saved = chatService.send(senderEmail, req);

        // Dono ko bhejo: receiver ko naya message, sender ko confirmation (id + timestamp ke saath)
        messagingTemplate.convertAndSendToUser(saved.getReceiverEmail(), "/queue/chat", saved);
        messagingTemplate.convertAndSendToUser(saved.getSenderEmail(), "/queue/chat", saved);
    }

    /** Koi bhi exception -> sirf usi user ko /user/queue/errors par jayega. */
    @MessageExceptionHandler
    @SendToUser(destinations = "/queue/errors", broadcast = false)
    public Map<String, String> handleError(Exception e) {
        return Map.of("error", e.getMessage() == null ? "Chat error" : e.getMessage());
    }
}

