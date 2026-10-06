# Today's Project Updates & Architecture Reference

This document summarizes the core architectural updates implemented today in the **GoSri** ride-sharing project, focusing on **JWT Authentication** and **WebSocket Live Location Tracking** enhancements.

---

## 1. JWT Authentication Updates
To support stateless API security alongside WebSocket handshakes, the JWT authentication flow was updated/documented as follows:

### Token Extraction Strategy (`JwtFilter.java`)
JWT tokens are extracted sequentially from three channels to maximize client compatibility:
1. **Cookies**: Looks for a cookie named `jwt`. (Primary channel used by standard web pages).
2. **HTTP Authorization Header**: Looks for a `Bearer <token>` pattern. (Used by API clients and mobile applications).
3. **Query Parameters**: Looks for `token` or `jwt` parameters (e.g., `/ws/general?token=...`). (Crucial fallback for WebSocket connections where custom headers are restricted during HTTP handshake).

### Spring Security Context Setup
Once verified, the filter extracts the user's `email` (as principal name) and `role` (e.g., `ROLE_CAPTAIN`, `ROLE_RIDER`) and registers a `UsernamePasswordAuthenticationToken` in Spring's security context:
- This authentication binds user identity to WebSocket sessions, enabling the server to resolve the user's email directly from `Principal.getName()` in WebSocket controllers and event listeners.

---

## 2. WebSocket Live Location Display & Disconnect Tracking (Captain Side)
We improved the reliability of the captain's live tracking status and solved the stale-captain tracking issue.

### Real-Time Disconnect Detection (`WebSocketEventListener.java`)
- **Problem**: Previously, when captains closed their tab, lost connection, or locked their phones, the server did not detect the drop immediately (waiting for a 90-second timeout).
- **Solution**: Created a spring event listener to capture STOMP WebSocket connect/disconnect events:
  - **`SessionConnectEvent`**: Adds the captain to an active session list.
  - **`SessionDisconnectEvent`**: Immediately removes them and triggers `setCaptainOffline(email)`, broadcasting status updates to all riders in real-time.

### Heartbeat Mechanism & TCP Timeout Fix (`WebSocketConfig.java`)
- Enabled STOMP heartbeats (ping/pong every 10 seconds) on the WebSocket broker using a `ThreadPoolTaskScheduler`.
- This ensures that if a captain abruptly loses network or closes the app, the TCP socket times out within 10-20 seconds, notifying the server to set them offline.
- Clients configure outgoing and incoming heartbeats:
  ```javascript
  captainStompClient.heartbeat.outgoing = 10000;
  captainStompClient.heartbeat.incoming = 10000;
  ```

### Live Location Filtering (`CaptainLocationService.java`)
- Fixed a bug in `findNearbyCaptains()` where captains with document verification status `"APPROVED"` were treated as having online location status.
- Restricted search results strictly to captains whose current location status is `"ONLINE"`.
- Lowered the auto-offline scheduled staleness threshold from 90 seconds to 30 seconds as a failsafe backup.

---

## 3. Real-Time Rider Side Subscriptions (`go-sri-booking.html`)
- Integrated SockJS and STOMP to subscribe riders to `/topic/captains/location-updates` and `/topic/captain/status`.
- Now, when captains move or go offline, the rider map updates marker positions and badges instantly in real-time, eliminating the latency of the 15-second polling interval.
