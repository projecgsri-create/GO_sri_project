package com.project.project1.captainLocation;

import java.security.Principal;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

@Component
public class WebSocketEventListener {

    private static final Set<String> activeCaptains = ConcurrentHashMap.newKeySet();
    private static final Set<String> activeUsers = ConcurrentHashMap.newKeySet();
    private static final Map<String, ScheduledFuture<?>> pendingOfflineTasks = new ConcurrentHashMap<>();
    private static final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);
    private static final long DISCONNECT_GRACE_PERIOD_MS = 10000;

    @Autowired
    private CaptainLocationService captainLocationService;

    private String extractEmail(StompHeaderAccessor headerAccessor) {
        Principal principal = headerAccessor.getUser();
        if (principal != null) {
            return principal.getName();
        }
        return null;
    }

    @EventListener
    public void handleWebSocketConnectListener(SessionConnectEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        String email = extractEmail(headerAccessor);
        if (email != null && !email.isEmpty()) {
            activeUsers.add(email);
            System.out.println("[WS] WebSocket connected for email: " + email);

            ScheduledFuture<?> pendingTask = pendingOfflineTasks.remove(email);
            if (pendingTask != null) {
                pendingTask.cancel(false);
                System.out.println("[WS] Cancelled pending offline for: " + email);
            }

            Principal principal = headerAccessor.getUser();
            if (principal instanceof Authentication) {
                Authentication auth = (Authentication) principal;
                if (auth.getAuthorities() != null) {
                    for (var authority : auth.getAuthorities()) {
                        if ("ROLE_CAPTAIN".equals(authority.getAuthority())) {
                            activeCaptains.add(email);
                            System.out.println("[WS] Captain added to active set: " + email);
                            break;
                        }
                    }
                }
            }
        }
    }

    @EventListener
    public void handleWebSocketDisconnectListener(SessionDisconnectEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        String email = extractEmail(headerAccessor);
        if (email != null && !email.isEmpty()) {
            activeUsers.remove(email);
            activeCaptains.remove(email);
            try {
                captainLocationService.setCaptainOffline(email);
                System.out.println("[WS] Captain set to OFFLINE on disconnect: " + email);
            } catch (Exception e) {
                System.err.println("[WS] Disconnect offline handler error: " + e.getMessage());
            }
        }
    }

    public static boolean isCaptainWebSocketActive(String email) {
        if (email == null) return false;
        return activeCaptains.contains(email);
    }

    public static boolean isUserWebSocketActive(String email) {
        if (email == null) return false;
        return activeUsers.contains(email);
    }
}
