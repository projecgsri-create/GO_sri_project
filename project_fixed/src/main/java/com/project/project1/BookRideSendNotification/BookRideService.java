package com.project.project1.BookRideSendNotification;

import java.util.List;
import java.time.LocalDateTime;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import com.mongodb.client.result.UpdateResult;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.Authentication;
import org.springframework.scheduling.annotation.Scheduled;
import com.project.project1.captain.CaptainRepository;
import com.project.project1.captain.Captain;
import com.project.project1.wallet.WalletService;

import java.util.Map;
import org.springframework.messaging.simp.SimpMessagingTemplate;

@Service
public class BookRideService {

    @Autowired
    BookRideRepository bookRideRepository;

    @Autowired
    CaptainRepository captainRepository;

    @Autowired
    MongoTemplate mongoTemplate;

    @Autowired
    WalletService walletService;

    @Autowired(required = false)
    SimpMessagingTemplate messagingTemplate;

    private void notifyRiderStatusChange(String bookingId, String newStatus) {
        try {
            if (messagingTemplate != null && bookingId != null) {
                BookRideEntity booking = bookRideRepository.findById(bookingId).orElse(null);
                if (booking != null && booking.getRiderEmail() != null) {
                    Map<String, Object> payload = Map.of(
                        "type", "RIDE_STATUS_UPDATE",
                        "bookingId", booking.getId(),
                        "riderEmail", booking.getRiderEmail(),
                        "captainEmail", booking.getCaptainEmail() != null ? booking.getCaptainEmail() : "",
                        "status", newStatus.toUpperCase(),
                        "timestamp", System.currentTimeMillis()
                    );
                    String riderEmail = booking.getRiderEmail().toLowerCase().trim();
                    messagingTemplate.convertAndSendToUser(riderEmail, "/queue/notifications", payload);
                }
            }
        } catch (Exception ex) {
            System.err.println("Failed to send rider notification via WebSocket: " + ex.getMessage());
        }
    }

    public BookRideEntity BookRide(BookRideEntity bookRideEntity) {
        BookRideEntity saved = bookRideRepository.save(bookRideEntity);
        notifyCaptainNewRideRequest(saved);
        return saved;
    }

    private void notifyCaptainNewRideRequest(BookRideEntity booking) {
        try {
            if (messagingTemplate != null && booking != null && booking.getCaptainEmail() != null && !booking.getCaptainEmail().isBlank()) {
                String captainEmail = booking.getCaptainEmail().toLowerCase().trim();
                messagingTemplate.convertAndSendToUser(captainEmail, "/queue/ride-requests", booking);
            }
        } catch (Exception ex) {
            System.err.println("Failed to send ride request to captain via WebSocket: " + ex.getMessage());
        }
    }

    public List<BookRideEntity> getAllBookRide() {
        return bookRideRepository.findAll();
    }

    public boolean acceptOrRejectBooking(String bookingId, String captainEmail, String newStatus) {
        String upperStatus = newStatus.toUpperCase();
        if (!upperStatus.equals("ACCEPTED") && !upperStatus.equals("REJECTED")) {
            throw new IllegalArgumentException("Invalid status value");
        }
        Query query = new Query(
            Criteria.where("id").is(bookingId)
                    .and("status").is("PENDING")
                    .and("captainEmail").regex("^" + Pattern.quote(captainEmail) + "$", "i")
        );
        Update update = new Update()
            .set("status", upperStatus)
            .set("seenByRider", false)
            .set("updatedAt", LocalDateTime.now());
        UpdateResult result = mongoTemplate.updateFirst(query, update, BookRideEntity.class);
        if (result.getModifiedCount() > 0) {
            notifyRiderStatusChange(bookingId, upperStatus);
            return true;
        }
        return false;
    }

    public boolean updateBookingStatus(String bookingId, String captainEmail, String newStatus) {
        String upperStatus = newStatus.toUpperCase();
        Query query = new Query(
            Criteria.where("id").is(bookingId)
                    .and("captainEmail").regex("^" + Pattern.quote(captainEmail) + "$", "i")
        );
        Update update = new Update()
            .set("status", upperStatus)
            .set("seenByRider", false)
            .set("updatedAt", LocalDateTime.now());
        UpdateResult result = mongoTemplate.updateFirst(query, update, BookRideEntity.class);
        if (result.getModifiedCount() > 0) {
            notifyRiderStatusChange(bookingId, upperStatus);
            return true;
        }
        return false;
    }

    public String getLoggedInUserEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()
                || auth instanceof org.springframework.security.authentication.AnonymousAuthenticationToken) {
            throw new RuntimeException("Not authenticated");
        }
        return auth.getName();
    }

    public String resolveCaptainEmailByPhone(String phone) {
        return captainRepository.findByPhone_no(phone)
            .map(Captain::getUseremail)
            .orElseThrow(() -> new IllegalArgumentException("No captain found for this phone number"));
    }

    public BookRideEntity getStatusIfOwner(String bookingId, String requesterEmail) {
        BookRideEntity booking = bookRideRepository.findById(bookingId)
            .orElseThrow(() -> new RuntimeException("Booking not found"));
        boolean isOwner = requesterEmail.equalsIgnoreCase(booking.getRiderEmail())
                        || requesterEmail.equalsIgnoreCase(booking.getCaptainEmail());
        if (!isOwner) {
            throw new org.springframework.security.access.AccessDeniedException("Not authorized to view this booking");
        }
        return booking;
    }

    public boolean markSeen(String bookingId, String role, String requesterEmail) {
        BookRideEntity booking = bookRideRepository.findById(bookingId)
            .orElseThrow(() -> new RuntimeException("Booking not found"));
        if (role.equalsIgnoreCase("CAPTAIN") && !requesterEmail.equalsIgnoreCase(booking.getCaptainEmail())) {
            throw new org.springframework.security.access.AccessDeniedException("Not your booking");
        }
        if (role.equalsIgnoreCase("RIDER") && !requesterEmail.equalsIgnoreCase(booking.getRiderEmail())) {
            throw new org.springframework.security.access.AccessDeniedException("Not your booking");
        }
        String field = role.equalsIgnoreCase("CAPTAIN") ? "seenByCaptain" : "seenByRider";
        Query query = new Query(Criteria.where("id").is(bookingId));
        Update update = new Update().set(field, true);
        return mongoTemplate.updateFirst(query, update, BookRideEntity.class).getModifiedCount() > 0;
    }

    public List<BookRideEntity> getBookingsForRider(String riderEmail) {
        Query query = new Query(
            Criteria.where("riderEmail").regex("^" + Pattern.quote(riderEmail) + "$", "i")
                    .and("removedByRider").ne(true)
        );
        return mongoTemplate.find(query, BookRideEntity.class);
    }

    public boolean removeBookingForRider(String bookingId, String riderEmail) {
        Query query = new Query(
            Criteria.where("id").is(bookingId)
                    .and("riderEmail").regex("^" + Pattern.quote(riderEmail) + "$", "i")
        );
        Update update = new Update().set("removedByRider", true);
        BookRideEntity booking = bookRideRepository.findById(bookingId).orElse(null);
        if (booking != null && "PENDING".equals(booking.getStatus())) {
            update.set("status", "CANCELLED");
        }
        return mongoTemplate.updateFirst(query, update, BookRideEntity.class).getModifiedCount() > 0;
    }

    @Scheduled(fixedRate = 60000)
    public void expireOldPendingRequests() {
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(10);
        List<BookRideEntity> expiredCandidates =
            bookRideRepository.findByStatusAndCreatedAtBefore("PENDING", cutoff);
        for (BookRideEntity booking : expiredCandidates) {
            Query query = new Query(
                Criteria.where("id").is(booking.getId()).and("status").is("PENDING")
            );
            Update update = new Update()
                .set("status", "EXPIRED")
                .set("seenByRider", false)
                .set("updatedAt", LocalDateTime.now());
            mongoTemplate.updateFirst(query, update, BookRideEntity.class);
        }
        if (!expiredCandidates.isEmpty()) {
            System.out.println(expiredCandidates.size() + " booking(s) auto-expired.");
        }
    }

    public List<BookRideEntity> getPendingBookingsForCaptain(String captainEmail) {
        Query query = new Query(
            Criteria.where("captainEmail").regex("^" + Pattern.quote(captainEmail) + "$", "i")
                    .and("removedByCaptain").ne(true)
        );
        return mongoTemplate.find(query, BookRideEntity.class);
    }

    public boolean removeBookingForCaptain(String bookingId, String captainEmail) {
        Query query = new Query(
            Criteria.where("id").is(bookingId)
                    .and("captainEmail").regex("^" + Pattern.quote(captainEmail) + "$", "i")
        );
        Update update = new Update().set("removedByCaptain", true);
        return mongoTemplate.updateFirst(query, update, BookRideEntity.class).getModifiedCount() > 0;
    }

    public boolean completeBooking(String bookingId, String riderEmail, Integer rating, Double amount) {
        BookRideEntity booking = bookRideRepository.findById(bookingId).orElse(null);
        if (booking == null || (!"ACCEPTED".equals(booking.getStatus()) && !"ARRIVED".equals(booking.getStatus()) && !"TRAVELLING".equals(booking.getStatus())) || !riderEmail.equalsIgnoreCase(booking.getRiderEmail())) {
            return false;
        }
        Double transferAmount = (amount != null && amount > 0) ? amount : Double.valueOf(booking.getOffer());
        walletService.transferMoney(riderEmail, booking.getCaptainEmail(), transferAmount, bookingId, rating);
        Query query = new Query(
            Criteria.where("id").is(bookingId)
                    .and("status").in("ACCEPTED", "ARRIVED", "TRAVELLING")
                    .and("riderEmail").regex("^" + Pattern.quote(riderEmail) + "$", "i")
        );
        Update update = new Update()
            .set("status", "COMPLETED")
            .set("seenByCaptain", false)
            .set("seenByRider", true)
            .set("updatedAt", LocalDateTime.now());
        UpdateResult result = mongoTemplate.updateFirst(query, update, BookRideEntity.class);
        return result.getModifiedCount() > 0;
    }
}
