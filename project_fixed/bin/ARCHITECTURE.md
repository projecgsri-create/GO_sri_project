# GoSri (Go_sri) — System Architecture

> Ride-hailing platform (Rider + Captain) — Spring Boot backend serving both a Thymeleaf web app and a Flutter app, backed by MongoDB.

---

## 1. Overview & Tech Stack

| Layer | Technology |
|---|---|
| Framework | Spring Boot **3.2.5** (Java **17**) |
| Security | Spring Security + custom **JWT filter** (Bearer token, roles: `RIDER`, `CAPTAIN`, `ADMIN`) |
| Database | **MongoDB** — `Goshri_projectDB` (`mongodb://localhost:27017/Goshri_projectDB`, overridable via `SPRING_DATA_MONGODB_URI`) |
| Realtime | WebSocket / **STOMP** (SockJS) — simple broker on `/topic`, app prefix `/app` |
| Email | **SendGrid** (`config/EmailService.java`) |
| UI | Thymeleaf HTML pages + Flutter mobile app (`/api/flutter/**`) |
| Docs | Swagger / springdoc (`/swagger-ui/**`, `/v3/api-docs`) |
| Monitoring | Actuator + **Spring Boot Admin** server (`@EnableAdminServer`) |
| Build | Maven (`pom.xml`), Lombok 1.18.32 |
| Server port | `7890` (`PORT` env override; deployed on **Render**) |

---

## 2. High-Level Architecture

```
                        ┌──────────────────────────────┐
                        │  Clients                      │
                        │  • Web (Thymeleaf HTML)       │
                        │  • Flutter app (/api/flutter) │
                        │  • Swagger UI                 │
                        └──────────────┬───────────────┘
                                       │  HTTPS
                        ┌──────────────▼───────────────┐
                        │  Spring Security              │
                        │  JwtFilter (before            │
                        │  UsernamePasswordAuthFilter)  │
                        │  + role-based requestMatchers │
                        └──────────────┬───────────────┘
                                       │
        ┌──────────────────────────────┼──────────────────────────────┐
        │                              │                              │
┌───────▼────────┐          ┌──────────▼─────────┐         ┌──────────▼─────────┐
│ REST Controllers│          │ STOMP Controllers  │         │ Actuator /         │
│ 8 classes       │          │ @MessageMapping    │         │ Spring Boot Admin  │
│ (~81 endpoints) │          │ (WebSocket)        │         │ /actuator/**       │
└───────┬────────┘          └──────────┬─────────┘         └────────────────────┘
        │                              │
┌───────▼──────────────────────────────▼─────────┐
│ Service Layer (@Service × 13)                  │
│  business logic, OTP, password hashing (BCrypt)│
│  fare calc, ride matching, notifications       │
└───────┬──────────────────────────────┬─────────┘
        │                              │
┌───────▼────────┐            ┌────────▼────────────────┐
│ MongoRepository │            │ External services       │
│ (10 interfaces) │            │ • SendGrid (email)      │
│ + MongoTemplate │            │ • WebSocket broker      │
└───────┬────────┘            │   (/topic/*)            │
        │                     └─────────────────────────┘
┌───────▼────────┐
│  MongoDB        │
│  Goshri_projectDB│
│  (11 collections)│
└────────────────┘
```

**Communication rule:** `Controller → Service → Repository → MongoDB`. Controllers never touch repositories directly (except a few Thymeleaf view redirects). Cross-cutting: WebSocket broker pushes to `/topic/*`, SendGrid sends email.

---

## 3. Data Layer — MongoDB Collections (11)

Database: **`Goshri_projectDB`**

| # | Collection | `@Document` Entity | Repository (interface) | Key fields / indexes |
|---|---|---|---|---|
| 1 | `riders` | `rider/RiderEntity` | `RiderRepository` | `useremail`, `password`, `conformpassword`, `phonenumber`, `otp` — **unique index on email** |
| 2 | `rider_profiles` | `rider/RiderProfile` | `RiderprofileRepository` | profile details linked to rider email |
| 3 | `captains` | `captain/Captain` | `CaptainRepository` | `useremail`, `phone_no`, `password`, `otp` — unique email |
| 4 | `captain_profiles` | `captain/CaptainProfile` | `CaptainProfileRepository` | profile + KYC data |
| 5 | `BookRide_By_User` | `BookRideSendNotification/BookRideEntity` | `BookRideRepository` | ride bookings: `captainEmail`, `riderEmail`, `status`, `createdAt`, pickup/drop coords, fare |
| 6 | `fare_configurations` | `BookRideSendNotification/FareConfigEntity` | `FareConfigRepository` | per-distance/per-time fare rules, seeded at startup |
| 7 | `captain_locations` | `captainLocation/CaptainLocation` | `CaptainLocationRepository` | live captain position — **2dsphere GeoJSON index** on location |
| 8 | `document_uploads` | `document/DoucmentUpload` | `DocumentUploadRepository` | captain ID/licence docs, verification status |
| 9 | `notifications` | `wallet/entity/NotificationEntity` | `NotificationRepository` | ride/wallet notifications per user |
| 10 | `wallet_transactions` | `wallet/entity/WalletTransactionEntity` | `WalletTransactionRepository` | deposit/transfer/ride-payment ledger |
| 11 | `Capatine_verify` | `Captaineverify_onSecond_app/CaptoineVerifyEntity` | *(service uses MongoTemplate)* | second-app captain verification records |

### Custom queries (notable)

| Repository | Query | Notes |
|---|---|---|
| `RiderRepository` | `@Query({'useremail': {$regex: '^?0$', $options:'i'}}) findByUseremail` | ⚠️ **buggy regex** — metacharacters in email break the pattern (root cause of "non unique result" confusion). Should be derived `findByUseremailIgnoreCase` |
| `CaptainRepository` | same `@Query` pattern + `findByPhone_no` | ⚠️ same regex bug |
| `BookRideRepository` | derived: `findByCaptainEmailAndStatus[In]`, `findByStatusAndCreatedAtBefore`, `findByRiderEmailAndCreatedAtAfter` | used by expiry scheduler + notification feeds |

### In-memory (non-persistent) stores — lost on restart

| Store | Location | Purpose |
|---|---|---|
| `tempRiders` | `RiderController` static map | pending registration data before OTP verify |
| `storeOTP` | `RiderController` static map | generated OTPs for riders |
| Captain OTP maps | `CaptainController` | same for captain flow |
| `pendingOfflineTasks` | `WebSocketEventListener` | delayed captain-offline scheduled futures |

> ⚠️ Because `tempRiders` lives in memory **and** registration also writes to `riders`, duplicate documents can be created → the `Optional<...>` findBy queries then throw `Query returned non unique result` (500).

---

## 4. API Inventory (8 controllers, ~81 endpoints)

Auth column: **P** = public (permitAll), **R** = ROLE_RIDER, **C** = ROLE_CAPTAIN, **A** = ROLE_ADMIN, **R/C** = either.

### 4.1 `RiderController` (`src/.../rider/RiderController.java`)

| Method | Path | Auth | Purpose |
|---|---|---|---|
| GET | `/` | P | home/redirect |
| GET/POST | `/riderSignInForm` | P | sign-up form / send OTP |
| GET | `/rider/resendOtp` | P | resend signup OTP |
| GET/POST | `/riderotpverify` | P | verify signup OTP |
| GET/POST | `/riderSetPassword` | P | **set password** (bcrypt save → `riders`) |
| GET/POST | `/riderLogin` | P | login → JWT cookie/header |
| GET | `/riderLogout` | R | logout |
| POST | `/riderSaveProfile` | R | save profile → `rider_profiles` |
| GET | `/riderGetUserData` | R | fetch logged-in rider data |
| GET | `/riderGetProfile` | R | fetch profile |
| GET/POST | `/riderForgetPassword` | P | start forgot-password (email OTP) |
| GET/POST | `/riderVerifyForgetOtp` | P | verify forgot OTP |
| GET/POST | `/riderResetPassword` | P | reset password |

### 4.2 `CaptainController` (`src/.../captain/CaptainController.java`)

| Method | Path | Auth | Purpose |
|---|---|---|---|
| GET/POST | `/saveCaptaindata` | P | captain sign-up + OTP send |
| GET/POST | `/captainotpverify` | P | verify OTP |
| GET | `/captain/resendOtp` | P | resend OTP |
| GET/POST | `/captainsetpassword` | P | set password |
| GET/POST | `/login/captain` | P | captain login → JWT |
| GET | `/captainLogout` | C | logout |
| GET/POST | `/captainprofile` | C | view/save captain profile |
| GET | `/captainprofile/data` | C | profile data (JSON) |
| GET/POST | `/Captainforgetpassword` | P | forgot password |
| GET | `/captainResetPasswordCheck` | P | validate reset token |
| POST | `/captainResetPassword` | P | reset password |
| GET | `/homepagecaptainredirect` | C | dashboard redirect |
| GET/POST | `/document/upload` | C | upload documents (multi-part) |

### 4.3 `BookRideController` (`src/.../BookRideSendNotification/BookRideController.java`)

| Method | Path | Auth | Purpose |
|---|---|---|---|
| POST | `/bookRideSaveData_sendNotification` | R | **create booking** → `BookRide_By_User` + notify captains |
| GET | `/bookRide/notifications` | C | captain notification feed |
| GET | `/bookRide/rider/notifications` | R | rider notification feed |
| POST | `/bookRide/updateStatus` | C | captain updates ride status (accepted/ongoing/…) |
| POST | `/bookRide/markSeen` | R/C | mark notification seen |
| GET | `/bookRide/status` | R/C | poll booking status |
| POST | `/bookRide/remove` | C | captain rejects/removes booking |
| POST | `/bookRide/rider/remove` | R | rider cancels booking |
| GET | `/bookRide/payment-details` | R/C | payment summary |
| GET | `/api/estimate-fare` | R/C | fare estimate (`fare_configurations`) |
| GET | `/api/me` | R/C | current JWT principal |
| POST | `/bookRide/rider/complete` | R | rider completes ride → wallet debit |

### 4.4 `CaptainLocationController` (`src/.../captainLocation/CaptainLocationController.java`)

| Method | Path | Auth | Purpose |
|---|---|---|---|
| **STOMP** | `/app/captain/location` (`@MessageMapping`) | WS | live captain location push |
| POST | `/api/captain/location` | C | REST location update (fallback) |
| GET | `/api/captains/nearby` | R | nearby captains (geo query) |
| POST | `/bookRide/broadcast` | R | **broadcast ride request** to nearby captains |
| POST | `/api/captain/offline` | C | captain goes offline |
| GET | `/api/captains/match` | R | matched captains list |

### 4.5 `RideTrackingController` (`src/.../rideTracking/RideTrackingController.java`)

| Method | Path | Auth | Purpose |
|---|---|---|---|
| **STOMP** | `/app/location/{rideId}` (`@MessageMapping`) | WS | live location during ride → `/topic/ride/{rideId}` |
| GET | `/bookRide/tracking/{bookingId}` | R/C | tracking page / snapshot |
| POST | `/bookRide/tracking/update-coords` | C | captain updates coords |
| POST | `/bookRide/tracking/simulate` | C | simulated route movement (demo) |

### 4.6 `WalletController` (`src/.../wallet/WalletController.java`, base `/api/wallet`)

| Method | Path | Auth | Purpose |
|---|---|---|---|
| GET | `/api/wallet/balance` | R/C | wallet balance |
| GET | `/api/wallet/user-info` | R/C | wallet owner info |
| GET | `/api/wallet/transactions` | R/C | transaction history |
| POST | `/api/wallet/deposit` | R/C | add money |
| POST | `/api/wallet/transfer` | R/C | transfer (creates wallet docs) |
| GET | `/api/wallet/notifications` | R/C | wallet notifications |
| PATCH | `/api/wallet/notifications/{id}/read` | R/C | mark one read |
| PATCH | `/api/wallet/notifications/read-all` | R/C | mark all read |
| DELETE | `/api/wallet/notifications/{id}` | R/C | delete notification |

### 4.7 `DoucmentController` (`src/.../document/DoucmentController.java`)

| Method | Path | Auth | Purpose |
|---|---|---|---|
| GET | `/uploads/metadata` | C?/P | list uploaded docs metadata |
| GET | `/uploads/metadata/json` | **A** | admin JSON listing |
| GET | `/document/file` | R/C/A | download document file |
| GET | `/document/view` | C/A | view document |
| POST | `/document/verify` | **A** | approve/reject document |
| GET | `/document/status` | C | own document status |
| GET | `/document/approved` | C | approved docs list |
| GET | `/api/captain/document-status` | C | captain doc status (JSON) |
| GET | `/document-verify.html` | **A** | admin verify UI |
| GET | `/admin-login.html` | P | admin login page |
| GET | `/api/test/docs` | P | test endpoint |

### 4.8 `ControllerCaptaineVerify` (`src/.../Captaineverify_onSecond_app/`)

| Method | Path | Auth | Purpose |
|---|---|---|---|
| GET | `/saveCaptaineVerifiction` | C | save second-app verification |
| GET | `/read_data` | C | read verification records |

### 4.9 Flutter endpoints (`/api/flutter/**`)

Registered in the **public permitAll list** in `SecurityConfig` (`/api/flutter/login`, `register`, `verify-otp`, `set-password`, `captain/login|register|verify-otp|set-password`, `fare/configurations/**`) — but ⚠️ **no controller currently serves these paths** (see Known Issues; served rules appear to be legacy/dead).

---

## 5. Core Flow Chains (step-by-step)

### 5.1 Rider registration → login
```
POST /riderSignInForm
  → RiderController: generate OTP, stash data in static tempRiders + storeOTP
  → SendGrid email OTP
POST /riderotpverify
  → OTP match → tempRiders data
POST /riderSetPassword
  → RiderService.updatePassword(): BCrypt-encode password + conformpassword
  → RiderRepository.save() → collection `riders`   ⚠️ duplicate-doc risk (see §11)
POST /riderLogin
  → RiderService.loginUser(): BCrypt matches() → JWT issued (claims: email, role=RIDER)
  → returned in response body/cookie; subsequent calls use Authorization: Bearer
```

### 5.2 Captain registration → document verify → approval
```
POST /saveCaptaindata → OTP → POST /captainotpverify → POST /captainsetpassword
POST /login/captain → JWT (role=CAPTAIN)
POST /document/upload (multipart) → DocumentUploadRepository → `document_uploads`
POST /document/verify (ADMIN) → status updated → CaptainStatusBroadcastService
  → STOMP broadcast on /topic → captain dashboard refreshes (approval sync)
```

### 5.3 Ride booking (broadcast + direct match)
```
GET  /api/estimate-fare → FareService reads `fare_configurations` → fare quote
POST /bookRideSaveData_sendNotification (RIDER)
  → BookRideService.save → `BookRide_By_User` (status REQUESTED)
  → nearby captain query (geo, `captain_locations` 2dsphere)
  → notifications created → STOMP push /topic/...
POST /bookRide/broadcast (RIDER)
  → CaptainLocationService → RideMatchingAlgorithmService → /topic push to all nearby
Captain accepts → POST /bookRide/updateStatus (CAPTAIN) → status ACCEPTED
  → CaptainStatusBroadcastService → /topic → rider UI shows accepted
```

### 5.4 Live tracking
```
Captain: @MessageMapping("/captain/location")  → /topic/captain-location
Captain: @MessageMapping("/location/{rideId}") → /topic/ride/{rideId}  (rider subscribes)
REST fallback: POST /bookRide/tracking/update-coords
```

### 5.5 Ride completion → wallet payment
```
POST /bookRide/rider/complete (RIDER)
  → fare computed → WalletService.transferMoney (rider → captain)
  → wallet_transactions ledger + notification rows
  ⚠️ transferMoney may also upsert rider/captain docs (duplicate-doc risk)
```

### 5.6 Forgot password (rider & captain)
```
POST /riderForgetPassword → OTP email → /riderVerifyForgetOtp → /riderResetPassword
POST /Captainforgetpassword → /captainResetPasswordCheck → /captainResetPassword
```

---

## 6. Service Layer & Communication Map

**13 `@Service` classes:**

| Service | Package | Depends on |
|---|---|---|
| `RiderService` | rider | `RiderRepository` |
| `CaptainService` | captain | `CaptainRepository` |
| `BookRideService` | BookRideSendNotification | `BookRideRepository`, notifications, STOMP template |
| `FareService` | BookRideSendNotification | `FareConfigRepository` |
| `CaptainLocationService` | captainLocation | `CaptainLocationRepository` |
| `CaptainStatusBroadcastService` | captainLocation | STOMP `SimpMessagingTemplate` |
| `RideMatchingAlgorithmService` | captainLocation | geo query on `captain_locations` |
| `RideTrackingService` | rideTracking | `BookRideRepository` |
| `WalletService` | wallet | `WalletTransactionRepository`, `NotificationRepository` |
| `NotificationService` | wallet | `NotificationRepository` |
| `CaptioneVerifyService` | Captaineverify_onSecond_app | MongoTemplate → `Capatine_verify` |
| `EmailService` | config | SendGrid |
| (document verification) | document | `DocumentUploadRepository` |

**Call direction:** `Controller → Service → Repository/MongoTemplate → MongoDB` — no circular service dependencies; WebSocket events flow `Controller → SimpMessagingTemplate → broker → subscribers`.

**Config classes:** `SecurityConfig` (filters + rules), `WebSocketConfig` (broker), `SchedulingConfig` (`@EnableScheduling`), `SwaggerConfig`, `EmailService` (SendGrid).

---

## 7. WebSocket / STOMP Map

| Item | Value |
|---|---|
| Endpoints (SockJS) | `/ws/ride-tracking`, `/ws/general` |
| App prefix | `/app` (send to server) |
| Broker prefix | `/topic` (subscribe) |
| Client→server | `/app/captain/location`, `/app/location/{rideId}` |
| Server→client topics | `/topic/*` (captain location, ride status, ride `{rideId}` coords) |
| Lifecycle | `WebSocketEventListener` — connect/disconnect; schedules delayed captain-offline (30s) on disconnect |

---

## 8. Security Architecture

**JWT flow:** `JwtFilter` runs before `UsernamePasswordAuthenticationFilter`; parses `Authorization: Bearer` / cookie → validates signature/exp → sets `Authentication` with role authorities. Invalid/missing → JSON 401 body (see `SecurityConfig.java:85-91`).

**Role rules** (from `SecurityConfig.java:92-222`):

| Role | Protected paths (sample) |
|---|---|
| ADMIN | `/document-verify.html`, `/document/verify`, `/uploads/metadata/json` |
| CAPTAIN or ADMIN | `/document/view` |
| RIDER | `/riderGetUserData`, `/riderSaveProfile`, `/bookRideSaveData_sendNotification`, `/bookRide/rider/**`, `/bookRide/broadcast`, `/api/captains/nearby` … |
| CAPTAIN | `/document/upload`, `/bookRide/updateStatus`, `/api/captain/location`, `/captainprofile`, `/bookRide/tracking/update-coords` … |
| RIDER or CAPTAIN | `/bookRide/tracking/**`, `/api/estimate-fare`, `/bookRide/status`, `/api/wallet/**` … |
| Public (permitAll) | auth flows (`/riderLogin`, `/riderSetPassword`, `/captainotpverify` …), Swagger, `/ws/**`, `/actuator/**`, static assets, `/api/flutter/*` auth |

Anything else → `.anyRequest().authenticated()`.

---

## 9. External Integrations

| Integration | Where | Notes |
|---|---|---|
| **SendGrid email** | `config/EmailService.java` | OTP + forgot-password + admin alerts; API key in `application.properties` (`SENDGRID_API_KEY`) ⚠️ committed in repo |
| **Actuator + Spring Boot Admin** | `ProjectApplication` `@EnableAdminServer` | `/actuator/**`, `/admin` publicly exposed ⚠️ |
| **Swagger / springdoc** | `swagger/SwaggerConfig` | `/v3/api-docs`, `/swagger-ui` |
| Maps / payment gateway | — | ❌ none — distance/fare computed from stored coords; payment is internal wallet only |

---

## 10. Scheduled Jobs & Startup Tasks

| Job | Where | Interval | Purpose |
|---|---|---|---|
| Expire stale bookings | `BookRideService.java:172` `@Scheduled(fixedRate=60000)` | 60 s | `findByStatusAndCreatedAtBefore` → mark EXPIRED, notify |
| Captain auto-offline | `CaptainLocationService.java:501` `@Scheduled(fixedRate=30000)` | 30 s | stale locations → offline |
| Fare seeding | startup (`FareService` / `SchedulingConfig`) | once | upsert default `fare_configurations` |
| Geo index init | startup | once | ensure 2dsphere index on `captain_locations` |

`SchedulingConfig` enables `@EnableScheduling`.

---

## 11. Known Issues / Warnings

1. **Duplicate rider documents → HTTP 500** `Query returned non unique result`
   - `RiderController` registration writes via `tempRiders` path + `riderSetPassword` insert; `WalletService.transferMoney` can also create rider/captain docs without password → multiple docs with same `useremail`.
   - `findByUseremail` returns `Optional<>` → Spring Data throws when >1 match.
   - **Fix plan (not yet applied):** DB cleanup (aggregate by `useremail`, keep one) + derived `findFirstByUseremailIgnoreCase` + controller duplicate-insert guard.
2. **Buggy `@Query` regex** — `RiderRepository.java:10`, `CaptainRepository.java:10`, `RiderprofileRepository.java:10`: `'^?0$'` regex misbehaves with metacharacters (`+`, `.`, `@` in emails). Derived `IgnoreCase` methods escape input safely — should be used instead.
3. **Secrets in repo** — JWT secret (`application.properties`), SendGrid API key committed. Move to env vars (Render env).
4. **No CORS configuration** — Flutter/web from another origin will fail unless same-origin.
5. **Dead `/api/flutter/**` rules** — SecurityConfig permits ~15 `/api/flutter/*` endpoints but no controller serves them (except patterns overlapping real routes); either legacy or incomplete.
6. **In-memory OTP/registration maps** — `tempRiders`, `storeOTP` lost on restart → stuck registrations; multi-instance deployments break (Render single instance OK).
7. **Actuator + Admin dashboard public** — `/actuator/**`, `/admin` are permitAll → expose health/env info publicly.
8. **Local dev** — MongoDB must run locally; wrapper `./mvnw` broken on this machine (missing PowerShell), use installed `mvn`.

---

*Generated from source analysis of `project_fixed/` (Spring Boot 3.2.5, 8 controllers, 10 repositories, 11 collections, 13 services).*
