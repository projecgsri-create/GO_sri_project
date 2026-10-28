package com.project.project1.chatmodule;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.project.project1.BookRideSendNotification.BookRideEntity;
import com.project.project1.BookRideSendNotification.BookRideRepository;

@Service
public class ChatService {

    /** Chat sirf in ride-status mein allowed hai (captain assign ho chuka ho). */
    private static final Set<String> ACTIVE = Set.of("ACCEPTED", "ARRIVED", "TRAVELLING");
    private static final int MAX_LEN = 1000;

    /** false = sirf preset (quick) messages. true = free typing bhi allowed. */
    @Value("${chat.allow-free-text:false}")
    private boolean allowFreeText;

    /** Itne din baad messages MongoDB TTL se apne aap delete. */
    @Value("${chat.retention-days:7}")
    private long retentionDays;

    /** Ek ride me ek user kitne messages bhej sakta hai. */
    @Value("${chat.max-messages-per-sender:30}")
    private long maxPerSender;

    /** Do messages ke beech kam se kam gap (milliseconds). */
    @Value("${chat.min-interval-ms:1000}")
    private long minIntervalMs;

    @Autowired private ChatMessageRepository chatRepo;
    @Autowired private BookRideRepository bookRideRepo;

    public boolean isFreeTextAllowed() {
        return allowFreeText;
    }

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

        String cleanSender = senderEmail.toLowerCase().trim();
        boolean senderIsRider = cleanSender.equalsIgnoreCase(ride.getRiderEmail());
        String role = senderIsRider ? "RIDER" : "CAPTAIN";

        // ---- message ka text tay karo: preset code ya (agar allowed) free text ----
        String code = req.getCode() == null ? null : req.getCode().trim().toUpperCase();
        String text;
        if (code != null && !code.isEmpty()) {
            ChatQuickMessages.Item item = ChatQuickMessages.forRole(role).get(code);
            if (item == null) throw new IllegalArgumentException("Invalid message code");
            text = item.en();
        } else if (allowFreeText) {
            code = null;
            text = req.getContent() == null ? "" : req.getContent().trim();
            if (text.isEmpty()) throw new IllegalArgumentException("Message cannot be empty");
            if (text.length() > MAX_LEN) throw new IllegalArgumentException("Message too long (max " + MAX_LEN + ")");
        } else {
            throw new IllegalArgumentException("Only quick messages are allowed. Send a valid 'code'.");
        }

        // ---- spam control ----
        String rideId = ride.getId();
        if (chatRepo.countByRideIdAndSenderEmailIgnoreCase(rideId, cleanSender) >= maxPerSender)
            throw new IllegalStateException("Message limit reached for this ride");

        LocalDateTime now = LocalDateTime.now();
        ChatCollection last = chatRepo.findTopByRideIdAndSenderEmailIgnoreCaseOrderByTimestampDesc(rideId, cleanSender);
        if (last != null && last.getTimestamp() != null
                && Duration.between(last.getTimestamp(), now).toMillis() < minIntervalMs)
            throw new IllegalStateException("Please wait a moment before sending another message");

        String receiverEmail = senderIsRider ? ride.getCaptainEmail() : ride.getRiderEmail();
        if (receiverEmail != null) {
            receiverEmail = receiverEmail.toLowerCase().trim();
        }

        ChatCollection m = new ChatCollection();
        m.setRideId(rideId);
        m.setSenderEmail(cleanSender);
        m.setSenderRole(role);
        m.setReceiverEmail(receiverEmail);
        m.setCode(code);
        m.setContent(text);
        m.setTimestamp(now);
        m.setExpiresAt(Date.from(Instant.now().plus(retentionDays, ChronoUnit.DAYS)));
        return chatRepo.save(m);
    }

    /** Is user (rider/captain) ke liye allowed preset messages. */
    public List<ChatQuickMessages.Item> quickMessages(String rideId, String email) {
        if (email == null) throw new SecurityException("Not authenticated");
        BookRideEntity ride = loadRide(rideId);
        if (!isParticipant(ride, email)) throw new SecurityException("You are not part of this ride");
        String role = email.equalsIgnoreCase(ride.getRiderEmail()) ? "RIDER" : "CAPTAIN";
        return ChatQuickMessages.listFor(role);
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
