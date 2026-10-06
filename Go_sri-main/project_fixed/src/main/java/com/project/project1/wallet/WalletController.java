package com.project.project1.wallet;

import com.project.project1.wallet.dto.AddFundsRequest;
import com.project.project1.wallet.dto.DepositResponse;
import com.project.project1.wallet.dto.NotificationResponse;
import com.project.project1.wallet.dto.TransactionResponse;
import com.project.project1.wallet.dto.TransferRequest;
import com.project.project1.wallet.dto.WalletBalanceResponse;
import com.project.project1.wallet.entity.WalletTransactionEntity;
import com.project.project1.wallet.exception.InsufficientBalanceException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/wallet")
@RequiredArgsConstructor
public class WalletController {

    private final WalletService walletService;
    private final NotificationService notificationService;

    @GetMapping("/balance")
    public ResponseEntity<WalletBalanceResponse> getBalance(@RequestParam(required = false) String role) {
        return ResponseEntity.ok(walletService.getWalletBalance(getEmail(), role));
    }

    @GetMapping("/user-info")
    public ResponseEntity<Map<String, Object>> getUserInfo(@RequestParam(required = false) String role) {
        return ResponseEntity.ok(walletService.getUserInfo(getEmail(), role));
    }

    @GetMapping("/transactions")
    public ResponseEntity<List<TransactionResponse>> getTransactions(@RequestParam(required = false) String role) {
        return ResponseEntity.ok(walletService.getTransactions(getEmail(), role));
    }

    @PostMapping("/deposit")
    public ResponseEntity<DepositResponse> deposit(@RequestBody @Valid AddFundsRequest request) {
        DepositResponse response = walletService.depositToWallet(getEmail(), request.getAmount(), request.getRole());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/transfer")
    public ResponseEntity<?> transfer(@RequestBody @Valid TransferRequest request) {
        String userEmail = getEmail();
        WalletTransactionEntity txn = walletService.transferMoney(
            userEmail, request.getCaptainEmail(), request.getAmount(), request.getRideId(), request.getRating()
        );
        return ResponseEntity.ok(Map.of(
            "success", true,
            "message", "Payment of \u20B9" + request.getAmount().intValue() + " sent successfully!",
            "transactionId", txn.getId()
        ));
    }

    @GetMapping("/notifications")
    public ResponseEntity<List<NotificationResponse>> getNotifications(@RequestParam(required = false) String role) {
        if (role == null || role.trim().isEmpty()) {
            role = getRole();
        }
        return ResponseEntity.ok(notificationService.getNotifications(getEmail(), role));
    }

    @PatchMapping("/notifications/{id}/read")
    public ResponseEntity<String> markAsRead(@PathVariable String id) {
        notificationService.markAsRead(id);
        return ResponseEntity.ok("Notification marked as read");
    }

    @PatchMapping("/notifications/read-all")
    public ResponseEntity<String> markAllAsRead(@RequestParam(required = false) String role) {
        if (role == null || role.trim().isEmpty()) {
            role = getRole();
        }
        notificationService.markAllAsRead(getEmail(), role);
        return ResponseEntity.ok("All notifications marked as read");
    }

    @DeleteMapping("/notifications/{id}")
    public ResponseEntity<String> deleteNotification(@PathVariable String id) {
        notificationService.deleteNotification(id);
        return ResponseEntity.ok("Notification deleted");
    }

    @ExceptionHandler(InsufficientBalanceException.class)
    public ResponseEntity<Map<String, Object>> handleInsufficientBalance(InsufficientBalanceException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of(
            "success", false,
            "message", e.getMessage()
        ));
    }

    private String getEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            throw new RuntimeException("Not authenticated");
        }
        return auth.getName();
    }

    private String getRole() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return "RIDER";
        return auth.getAuthorities().stream()
            .findFirst()
            .map(a -> a.getAuthority().replace("ROLE_", ""))
            .orElse("RIDER");
    }
}
