package com.project.project1.wallet;

import com.project.project1.captain.Captain;
import com.project.project1.captain.CaptainRepository;
import com.project.project1.rider.RiderEntity;
import com.project.project1.rider.RiderRepository;
import com.project.project1.wallet.dto.DepositResponse;
import com.project.project1.wallet.dto.TransactionResponse;
import com.project.project1.wallet.dto.WalletBalanceResponse;
import com.project.project1.wallet.entity.WalletTransactionEntity;
import com.project.project1.wallet.exception.InsufficientBalanceException;
import com.project.project1.wallet.repository.WalletTransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class WalletService {

    private final RiderRepository riderRepository;
    private final CaptainRepository captainRepository;
    private final WalletTransactionRepository transactionRepository;
    private final NotificationService notificationService;

    public DepositResponse depositToWallet(String email, Double amount, String role) {
        Double previousBalance = null;
        Double newBalance = null;
        String transactionId = "TXN_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        boolean isCaptain = "CAPTAIN".equalsIgnoreCase(role);

        if (isCaptain) {
            Optional<Captain> captainOpt = captainRepository.findByUseremail(email);
            if (captainOpt.isPresent()) {
                Captain captain = captainOpt.get();
                previousBalance = captain.getWalletBalance();
                if (previousBalance == null) previousBalance = 500.0;
                newBalance = previousBalance + amount;
                captain.setWalletBalance(newBalance);
                captainRepository.save(captain);
            }
        } else if ("RIDER".equalsIgnoreCase(role)) {
            Optional<RiderEntity> riderOpt = riderRepository.findByUseremail(email);
            if (riderOpt.isPresent()) {
                RiderEntity rider = riderOpt.get();
                previousBalance = rider.getWalletBalance();
                if (previousBalance == null) previousBalance = 500.0;
                newBalance = previousBalance + amount;
                rider.setWalletBalance(newBalance);
                riderRepository.save(rider);
            }
        }

        if (newBalance == null) {
            Optional<RiderEntity> rider = riderRepository.findByUseremail(email);
            if (rider.isPresent()) {
                previousBalance = rider.get().getWalletBalance();
                if (previousBalance == null) previousBalance = 500.0;
                newBalance = previousBalance + amount;
                rider.get().setWalletBalance(newBalance);
                riderRepository.save(rider.get());
            } else {
                Captain captain = captainRepository.findByUseremail(email)
                        .orElseThrow(() -> new RuntimeException("Account not found: " + email));
                previousBalance = captain.getWalletBalance();
                if (previousBalance == null) previousBalance = 500.0;
                newBalance = previousBalance + amount;
                captain.setWalletBalance(newBalance);
                captainRepository.save(captain);
            }
        }

        WalletTransactionEntity txn = WalletTransactionEntity.builder()
                .id(transactionId)
                .senderEmail("DEMO_BANK")
                .receiverEmail(email)
                .amount(amount)
                .rideId(null)
                .status("SUCCESS")
                .type("CREDIT")
                .role(isCaptain ? "CAPTAIN" : "RIDER")
                .description("Wallet deposit - " + amount)
                .timestamp(LocalDateTime.now())
                .build();
        transactionRepository.save(txn);
        notificationService.sendDepositNotification(email, amount, newBalance, transactionId, isCaptain ? "CAPTAIN" : "RIDER");
        log.info("Deposit SUCCESS: {} added to {} | New balance: {}", amount, email, newBalance);

        return DepositResponse.builder()
                .email(email)
                .amountAdded(amount)
                .previousBalance(previousBalance)
                .newBalance(newBalance)
                .transactionId(transactionId)
                .message(amount.intValue() + " successfully added to your GoSri wallet!")
                .timestamp(LocalDateTime.now())
                .build();
    }

    public WalletTransactionEntity transferMoney(String riderEmail, String captainEmail, Double amount,
            String rideId, Integer rating) {
        RiderEntity rider = riderRepository.findByUseremail(riderEmail)
                .orElseGet(() -> {
                    RiderEntity u = new RiderEntity();
                    u.setUseremail(riderEmail);
                    u.setUserName(riderEmail.split("@")[0]);
                    u.setWalletBalance(500.0);
                    return riderRepository.save(u);
                });

        Captain captain = captainRepository.findByUseremail(captainEmail)
                .orElseThrow(() -> new RuntimeException("Captain not found: " + captainEmail));

        Double riderPrev = rider.getWalletBalance();
        if (riderPrev == null) riderPrev = 500.0;

        Double captainPrev = captain.getWalletBalance();
        if (captainPrev == null) captainPrev = 500.0;

        if (riderPrev < amount) {
            throw new InsufficientBalanceException(
                    "Insufficient balance! Available: " + riderPrev + " | Required: " + amount);
        }

        rider.setWalletBalance(riderPrev - amount);
        captain.setWalletBalance(captainPrev + amount);

        Integer currentCompleted = captain.getCompletedRides();
        if (currentCompleted == null) currentCompleted = 0;
        captain.setCompletedRides(currentCompleted + 1);

        if (rating != null && rating >= 1 && rating <= 5) {
            Double currentAvg = captain.getAverageRating();
            if (currentAvg == null) currentAvg = 0.0;
            Integer currentCount = captain.getTotalRatingsCount();
            if (currentCount == null) currentCount = 0;
            Double newAvg = ((currentAvg * currentCount) + rating) / (currentCount + 1);
            captain.setAverageRating(newAvg);
            captain.setTotalRatingsCount(currentCount + 1);
        }

        riderRepository.save(rider);
        captainRepository.save(captain);

        String txnId = "TXN_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        WalletTransactionEntity txn = WalletTransactionEntity.builder()
                .id(txnId)
                .senderEmail(riderEmail)
                .receiverEmail(captainEmail)
                .amount(amount)
                .rideId(rideId)
                .status("SUCCESS")
                .type("DEBIT")
                .description("Ride payment - " + rideId)
                .timestamp(LocalDateTime.now())
                .build();
        transactionRepository.save(txn);
        notificationService.sendPaymentNotifications(riderEmail, captainEmail, amount, rideId);
        log.info("Transfer SUCCESS: {} from {} to {} | Ride: {}", amount, riderEmail, captainEmail, rideId);
        return txn;
    }

    public WalletBalanceResponse getWalletBalance(String email, String role) {
        Double balance = null;
        boolean isCaptain = "CAPTAIN".equalsIgnoreCase(role);
        if (isCaptain) {
            Optional<Captain> captain = captainRepository.findByUseremail(email);
            if (captain.isPresent()) balance = captain.get().getWalletBalance();
        } else if ("RIDER".equalsIgnoreCase(role)) {
            Optional<RiderEntity> rider = riderRepository.findByUseremail(email);
            if (rider.isPresent()) balance = rider.get().getWalletBalance();
        }
        if (balance == null) {
            Optional<RiderEntity> rider = riderRepository.findByUseremail(email);
            if (rider.isPresent()) {
                balance = rider.get().getWalletBalance();
            } else {
                balance = captainRepository.findByUseremail(email)
                        .orElseThrow(() -> new RuntimeException("Not found"))
                        .getWalletBalance();
            }
        }
        if (balance == null) balance = 500.0;
        return WalletBalanceResponse.builder()
                .email(email).balance(balance).currency("INR").lastUpdated(LocalDateTime.now()).build();
    }

    public Map<String, Object> getUserInfo(String email, String role) {
        Map<String, Object> info = new HashMap<>();
        boolean isCaptain = "CAPTAIN".equalsIgnoreCase(role);
        if (isCaptain) {
            Optional<Captain> captain = captainRepository.findByUseremail(email);
            if (captain.isPresent()) {
                Captain c = captain.get();
                info.put("email", c.getUseremail());
                info.put("userName", c.getUserName());
                info.put("phone_no", c.getPhone_no());
                info.put("balance", c.getWalletBalance() != null ? c.getWalletBalance() : 500.0);
                info.put("role", "CAPTAIN");
                return info;
            }
        } else if ("RIDER".equalsIgnoreCase(role)) {
            Optional<RiderEntity> rider = riderRepository.findByUseremail(email);
            if (rider.isPresent()) {
                RiderEntity u = rider.get();
                info.put("email", u.getUseremail());
                info.put("userName", u.getUserName());
                info.put("phone_no", u.getPhone_no());
                info.put("balance", u.getWalletBalance() != null ? u.getWalletBalance() : 500.0);
                info.put("role", "RIDER");
                return info;
            }
        }
        Optional<RiderEntity> rider = riderRepository.findByUseremail(email);
        if (rider.isPresent()) {
            RiderEntity u = rider.get();
            info.put("email", u.getUseremail());
            info.put("userName", u.getUserName());
            info.put("phone_no", u.getPhone_no());
            info.put("balance", u.getWalletBalance() != null ? u.getWalletBalance() : 500.0);
            info.put("role", "RIDER");
        } else {
            Captain captain = captainRepository.findByUseremail(email)
                    .orElseThrow(() -> new RuntimeException("Account not found: " + email));
            info.put("email", captain.getUseremail());
            info.put("userName", captain.getUserName());
            info.put("phone_no", captain.getPhone_no());
            info.put("balance", captain.getWalletBalance() != null ? captain.getWalletBalance() : 500.0);
            info.put("role", "CAPTAIN");
        }
        return info;
    }

    public List<TransactionResponse> getTransactions(String email, String role) {
        List<TransactionResponse> result = new ArrayList<>();

        if (role == null || role.trim().isEmpty()) {
            try {
                org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
                if (auth != null && auth.getAuthorities() != null) {
                    for (org.springframework.security.core.GrantedAuthority authority : auth.getAuthorities()) {
                        if ("ROLE_CAPTAIN".equals(authority.getAuthority())) {
                            role = "CAPTAIN";
                            break;
                        }
                        if ("ROLE_RIDER".equals(authority.getAuthority())) {
                            role = "RIDER";
                            break;
                        }
                    }
                }
            } catch (Exception e) {
                // Ignore context lookup failures
            }
            if (role == null || role.trim().isEmpty()) {
                role = "RIDER"; // Fallback to Rider
            }
        }

        boolean isCaptain = "CAPTAIN".equalsIgnoreCase(role);

        if (isCaptain) {
            // Captain only sees:
            // 1. Deposits to Captain: receiverEmail = email, senderEmail = "DEMO_BANK", role = "CAPTAIN"
            transactionRepository.findByReceiverEmailAndSenderEmailAndRoleOrderByTimestampDesc(email, "DEMO_BANK", "CAPTAIN")
                    .forEach(t -> result.add(TransactionResponse.builder()
                            .transactionId(t.getId()).type("CREDIT").amount(t.getAmount())
                            .description(t.getDescription()).rideId(t.getRideId()).timestamp(t.getTimestamp()).build()));

            // 2. Earnings from rides: receiverEmail = email, senderEmail != "DEMO_BANK"
            transactionRepository.findByReceiverEmailAndSenderEmailNotOrderByTimestampDesc(email, "DEMO_BANK")
                    .forEach(t -> result.add(TransactionResponse.builder()
                            .transactionId(t.getId()).type("CREDIT").amount(t.getAmount())
                            .description(t.getDescription()).rideId(t.getRideId()).timestamp(t.getTimestamp()).build()));
        } else {
            // Rider only sees:
            // 1. Deposits to Rider: receiverEmail = email, senderEmail = "DEMO_BANK", role = "RIDER"
            transactionRepository.findByReceiverEmailAndSenderEmailAndRoleOrderByTimestampDesc(email, "DEMO_BANK", "RIDER")
                    .forEach(t -> result.add(TransactionResponse.builder()
                            .transactionId(t.getId()).type("CREDIT").amount(t.getAmount())
                            .description(t.getDescription()).rideId(t.getRideId()).timestamp(t.getTimestamp()).build()));

            // 2. Legacy deposits (where role is null): receiverEmail = email, senderEmail = "DEMO_BANK"
            transactionRepository.findByReceiverEmailAndSenderEmailAndRoleIsNullOrderByTimestampDesc(email, "DEMO_BANK")
                    .forEach(t -> result.add(TransactionResponse.builder()
                            .transactionId(t.getId()).type("CREDIT").amount(t.getAmount())
                            .description(t.getDescription()).rideId(t.getRideId()).timestamp(t.getTimestamp()).build()));

            // 3. Payments for rides: senderEmail = email
            transactionRepository.findBySenderEmailOrderByTimestampDesc(email)
                    .forEach(t -> result.add(TransactionResponse.builder()
                            .transactionId(t.getId()).type("DEBIT").amount(t.getAmount())
                            .description(t.getDescription()).rideId(t.getRideId()).timestamp(t.getTimestamp()).build()));
        }

        result.sort((a, b) -> b.getTimestamp().compareTo(a.getTimestamp()));
        return result;
    }
}
