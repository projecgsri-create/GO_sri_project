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

import io.swagger.v3.oas.annotations.Operation;

@RestController
@RequestMapping("/api/chat")
public class ChatRestController {

    @Autowired
    private ChatService chatService;

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    private ResponseEntity<?> unauthorized() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Unauthorized"));
    }

    /**
     * Ride ka participant nahi = 403, baaki galtiyan (validation, ride not found,
     * limit) = 400
     */
    private ResponseEntity<?> error(RuntimeException e) {
        HttpStatus status = (e instanceof SecurityException) ? HttpStatus.FORBIDDEN : HttpStatus.BAD_REQUEST;
        return ResponseEntity.status(status).body(Map.of("error", e.getMessage()));
    }

    private String email(Principal principal) {
        return principal.getName().toLowerCase().trim();
    }

    /** Chat history: /api/chat/{rideId}/messages ya /api/chat/history?rideId=... */
    @GetMapping("/{rideId}/messages")
    @Operation(summary = "get the chat history", description = "get the chat history with code like riched ,comming etc ....")
    public ResponseEntity<?> getMessagesByPath(@PathVariable String rideId, Principal principal) {
        if (principal == null || principal.getName() == null)
            return unauthorized();
        try {
            List<ChatCollection> messages = chatService.history(rideId, email(principal));
            return ResponseEntity.ok(messages);
        } catch (IllegalArgumentException | IllegalStateException | SecurityException e) {
            return error(e);
        }
    }

    @GetMapping("/history")
    public ResponseEntity<?> getMessagesByQuery(@RequestParam String rideId, Principal principal) {
        return getMessagesByPath(rideId, principal);
    }

    /**
     * Is user ke liye allowed preset messages (rider ko rider wale, captain ko
     * captain wale).
     */
    @GetMapping("/{rideId}/quick-messages")
    public ResponseEntity<?> quickMessages(@PathVariable String rideId, Principal principal) {
        if (principal == null || principal.getName() == null)
            return unauthorized();
        try {
            return ResponseEntity.ok(Map.of(
                    "allowFreeText", chatService.isFreeTextAllowed(),
                    "messages", chatService.quickMessages(rideId, email(principal))));
        } catch (IllegalArgumentException | IllegalStateException | SecurityException e) {
            return error(e);
        }
    }

    /** Padhe hue messages ko read mark karo. */
    @PostMapping("/{rideId}/mark-read")
    public ResponseEntity<?> markRead(@PathVariable String rideId, Principal principal) {
        if (principal == null || principal.getName() == null)
            return unauthorized();
        try {
            int markedCount = chatService.markRead(rideId, email(principal));
            return ResponseEntity.ok(Map.of("success", true, "markedCount", markedCount));
        } catch (IllegalArgumentException | IllegalStateException | SecurityException e) {
            return error(e);
        }
    }

    /**
     * WebSocket reconnect ho raha ho to REST se bhejne ka fallback. Body:
     * {"rideId": "...", "code": "REACHED"}
     */
    @PostMapping("/send")
    @Operation (summary = "send the message",description="message send kro  with code like riched ,comming etc ....")
    public ResponseEntity<?> sendMessage(@RequestBody ChatSendRequest req, Principal principal) {
        if (principal == null || principal.getName() == null)
            return unauthorized();
        try {
            ChatCollection saved = chatService.send(email(principal), req);
            // STOMP se bhi dono users ko batao (agar online hain)
            messagingTemplate.convertAndSendToUser(saved.getReceiverEmail(), "/queue/chat", saved);
            messagingTemplate.convertAndSendToUser(saved.getSenderEmail(), "/queue/chat", saved);
            return ResponseEntity.ok(saved);
        } catch (IllegalArgumentException | IllegalStateException | SecurityException e) {
            return error(e);
        }
    }
}
