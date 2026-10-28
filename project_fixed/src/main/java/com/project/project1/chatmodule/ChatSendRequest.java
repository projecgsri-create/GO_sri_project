package com.project.project1.chatmodule;

import lombok.Data;

/**
 * Client ye JSON /app/chat.send (ya POST /api/chat/send) par bhejta hai.
 * Sender ka email kabhi client se nahi liya jata (token se aata hai).
 *
 * Normal mode : sirf {"rideId": "...", "code": "REACHED"}
 * Free-text mode (chat.allow-free-text=true): {"rideId": "...", "content":
 * "..."} bhi chalega
 */
@Data
public class ChatSendRequest {
    private String rideId;
    private String code;
    private String content;
}
