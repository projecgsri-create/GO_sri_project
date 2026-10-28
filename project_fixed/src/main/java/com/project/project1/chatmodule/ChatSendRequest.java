package com.project.project1.chatmodule;
import lombok.Data;

/** Client ye JSON /app/chat.send par bhejta hai. Sender ka email kabhi client se nahi liya jata (token se aata hai). */
@Data
public class ChatSendRequest {
    private String rideId;
    private String content;
}

