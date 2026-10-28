package com.project.project1.config;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import com.project.project1.jwt.JwtUtil;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Autowired
    private JwtUtil jwtUtil;

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        ThreadPoolTaskScheduler te = new ThreadPoolTaskScheduler();
        te.setPoolSize(4);
        te.setThreadNamePrefix("ws-heartbeat-thread-");
        te.initialize();

        config.enableSimpleBroker("/topic", "/queue")
                .setHeartbeatValue(new long[]{5000, 5000})
                .setTaskScheduler(te);

        config.setApplicationDestinationPrefixes("/app");
        config.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws/ride-tracking")
                .setAllowedOriginPatterns("*")
                .withSockJS();
        registry.addEndpoint("/ws/general")
                .setAllowedOriginPatterns("*")
                .withSockJS();
        registry.addEndpoint("/ws/chat")
                .setAllowedOriginPatterns("*")
                .withSockJS();
    }

    @Override
    public void configureClientInboundChannel(org.springframework.messaging.simp.config.ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
                    String token = null;

                    // Check native headers for JWT (native headers are List<String>)
                    java.util.List<String> authValues = accessor.getNativeHeader("Authorization");
                    if (authValues != null && !authValues.isEmpty()) {
                        String authHeader = authValues.get(0);
                        if (authHeader != null && authHeader.startsWith("Bearer ")) {
                            token = authHeader.substring(7);
                        }
                    }

                    // Check native headers for jwt
                    if (token == null) {
                        java.util.List<String> jwtValues = accessor.getNativeHeader("jwt");
                        if (jwtValues != null && !jwtValues.isEmpty()) {
                            token = jwtValues.get(0);
                        }
                    }

                    if (token != null && jwtUtil.validateToken(token)) {
                        String rawEmail = jwtUtil.extractEmail(token);
                        String email = rawEmail != null ? rawEmail.toLowerCase().trim() : null;
                        String role = jwtUtil.extractRole(token);
                        List<GrantedAuthority> authorities = new ArrayList<>();
                        if (role != null && !role.trim().isEmpty()) {
                            authorities.add(new SimpleGrantedAuthority(role));
                        }
                        Authentication auth = new UsernamePasswordAuthenticationToken(email, null, authorities);
                        accessor.setUser(auth);
                        if (accessor.getSessionAttributes() != null) {
                            accessor.getSessionAttributes().put("email", email);
                        }
                    }
                } else if (accessor != null && accessor.getUser() == null && accessor.getSessionAttributes() != null) {
                    String email = (String) accessor.getSessionAttributes().get("email");
                    if (email != null) {
                        accessor.setUser(new UsernamePasswordAuthenticationToken(email.toLowerCase().trim(), null, java.util.Collections.emptyList()));
                    }
                }
                return message;
            }
        });
    }

}
