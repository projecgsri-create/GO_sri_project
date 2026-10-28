package com.project.project1.chatmodule;

import java.security.Principal;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chat")
public class ChatRestController {

    @Autowired
    private ChatService chatService;

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    /**
     * Fetch chat history for a ride.
     * Accessible by either path variable /api/chat/{rideId}/messages or param /api/chat/history?rideId=...
     */
    @GetMapping("/{rideId}/messages")
    public ResponseEntity<?> getMessagesByPath(@PathVariable String rideId, Principal principal) {
        if (principal == null || principal.getName() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Unauthorized"));
        }
        try {
            List<ChatCollection> messages = chatService.history(rideId, principal.getName().toLowerCase().trim());
            return ResponseEntity.ok(messages);
        } catch (IllegalArgumentException | IllegalStateException | SecurityException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/history")
    public ResponseEntity<?> getMessagesByQuery(@RequestParam String rideId, Principal principal) {
        return getMessagesByPath(rideId, principal);
    }

    /**
     * Mark unread messages for this ride as read.
     */
    @PostMapping("/{rideId}/mark-read")
    public ResponseEntity<?> markRead(@PathVariable String rideId, Principal principal) {
        if (principal == null || principal.getName() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Unauthorized"));
        }
        try {
            int markedCount = chatService.markRead(rideId, principal.getName().toLowerCase().trim());
            return ResponseEntity.ok(Map.of("success", true, "markedCount", markedCount));
        } catch (IllegalArgumentException | IllegalStateException | SecurityException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * REST fallback for sending chat message when WebSocket is reconnecting.
     */
    @PostMapping("/send")
    public ResponseEntity<?> sendMessage(@RequestBody ChatSendRequest req, Principal principal) {
        if (principal == null || principal.getName() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Unauthorized"));
        }
        try {
            ChatCollection saved = chatService.send(principal.getName().toLowerCase().trim(), req);
            // Also notify both users via STOMP if active
            messagingTemplate.convertAndSendToUser(saved.getReceiverEmail(), "/queue/chat", saved);
            messagingTemplate.convertAndSendToUser(saved.getSenderEmail(), "/queue/chat", saved);
            return ResponseEntity.ok(saved);
        } catch (IllegalArgumentException | IllegalStateException | SecurityException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }
}
