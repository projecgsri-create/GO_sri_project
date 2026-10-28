package com.project.project1.chatmodule;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.project.project1.BookRideSendNotification.BookRideEntity;
import com.project.project1.BookRideSendNotification.BookRideRepository;

@Service
public class ChatService {

    /** Chat sirf in ride-status mein allowed hai (captain assign ho chuka ho). */
    private static final Set<String> ACTIVE = Set.of("ACCEPTED", "ARRIVED", "TRAVELLING");
    private static final int MAX_LEN = 1000;

    @Autowired private ChatMessageRepository chatRepo;
    @Autowired private BookRideRepository bookRideRepo;

    private BookRideEntity loadRide(String rideId) {
        if (rideId == null || rideId.isBlank()) throw new IllegalArgumentException("rideId is required");
        return bookRideRepo.findById(rideId).orElseThrow(() -> new IllegalArgumentException("Ride not found"));
    }

    private boolean isParticipant(BookRideEntity ride, String email) {
        return email != null && (email.equalsIgnoreCase(ride.getRiderEmail())
                || email.equalsIgnoreCase(ride.getCaptainEmail()));
    }

    /** Message validate + save. Sender sirf wahi ho sakta hai jo is ride ka rider ya captain hai. */
    public ChatCollection send(String senderEmail, ChatSendRequest req) {
        if (senderEmail == null) throw new SecurityException("Not authenticated");
        BookRideEntity ride = loadRide(req.getRideId());
        if (!isParticipant(ride, senderEmail)) throw new SecurityException("You are not part of this ride");
        if (ride.getStatus() == null || !ACTIVE.contains(ride.getStatus()))
            throw new IllegalStateException("Chat is available only after the captain accepts the ride");

        String text = req.getContent() == null ? "" : req.getContent().trim();
        if (text.isEmpty()) throw new IllegalArgumentException("Message cannot be empty");
        if (text.length() > MAX_LEN) throw new IllegalArgumentException("Message too long (max " + MAX_LEN + ")");

        String cleanSender = senderEmail.toLowerCase().trim();
        boolean senderIsRider = cleanSender.equalsIgnoreCase(ride.getRiderEmail());
        String receiverEmail = senderIsRider ? ride.getCaptainEmail() : ride.getRiderEmail();
        if (receiverEmail != null) {
            receiverEmail = receiverEmail.toLowerCase().trim();
        }

        ChatCollection m = new ChatCollection();
        m.setRideId(ride.getId());
        m.setSenderEmail(cleanSender);
        m.setSenderRole(senderIsRider ? "RIDER" : "CAPTAIN");
        m.setReceiverEmail(receiverEmail);
        m.setContent(text);
        m.setTimestamp(LocalDateTime.now());
        return chatRepo.save(m);
    }

    public List<ChatCollection> history(String rideId, String email) {
        if (email == null) throw new SecurityException("Not authenticated");
        BookRideEntity ride = loadRide(rideId);
        if (!isParticipant(ride, email)) throw new SecurityException("You are not part of this ride");
        return chatRepo.findByRideIdOrderByTimestampAsc(rideId);
    }

    public int markRead(String rideId, String email) {
        if (email == null) throw new SecurityException("Not authenticated");
        BookRideEntity ride = loadRide(rideId);
        if (!isParticipant(ride, email)) throw new SecurityException("You are not part of this ride");
        String cleanEmail = email.toLowerCase().trim();
        List<ChatCollection> unread = chatRepo.findByRideIdAndReceiverEmailIgnoreCaseAndReadFalse(rideId, cleanEmail);
        unread.forEach(m -> m.setRead(true));
        chatRepo.saveAll(unread);
        return unread.size();
    }
}

