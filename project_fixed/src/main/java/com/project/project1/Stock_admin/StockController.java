package com.project.project1.Stock_admin;

import java.security.Principal;
import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.project.project1.jwt.Refreshtoken.AuthCookieService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;

@RestController
@Tag(name = "Stock Admin APIs", description = "Stock admin register, login and profile")
public class StockController {

    // Token ka role. "ROLE_" prefix zaroori hai, warna hasRole("STOCK_ADMIN") match nahi hoga
    public static final String ROLE_STOCK_ADMIN = "ROLE_STOCK_ADMIN";

    @Autowired
    private StockService service;

    @Autowired
    private AuthCookieService authCookieService;

    // ─────────────────────────────────────────────
    //  REGISTER  (sirf ADMIN token wala bana sakta hai)
    // ─────────────────────────────────────────────
    @Operation(summary = "Create a new stock admin (ADMIN only)")
    @PostMapping("/stock/register")
    public ResponseEntity<Map<String, Object>> register(
            @RequestParam String name,
            @RequestParam String email,
            @RequestParam String password) {
        return respond(service.register(name, email, password));
    }

    // ─────────────────────────────────────────────
    //  LOGIN  (public)
    // ─────────────────────────────────────────────
    @Operation(summary = "Stock admin login")
    @PostMapping("/stock/login")
    public ResponseEntity<Map<String, Object>> login(
            @RequestBody StockadminLogin body,
            HttpServletResponse response) {

        Map<String, Object> resp = new HashMap<>();

        Stockadmin admin = service.authenticate(body.getUseremail(), body.getPassword());

        // Email galat ho ya password, dono me same message (kisi ko pata na chale ki email exist karta hai)
        if (admin == null) {
            resp.put("status", "error");
            resp.put("message", "invalidCredentials");
            return ResponseEntity.badRequest().body(resp);
        }

        if (!admin.isActive()) {
            resp.put("status", "error");
            resp.put("message", "accountDisabled");
            return ResponseEntity.status(403).body(resp);
        }

        Map<String, String> t = authCookieService.issueTokens(response, admin.getUseremail(), ROLE_STOCK_ADMIN);
        service.markLoggedIn(admin);

        resp.put("status", "success");
        resp.put("message", "Login successful");
        resp.put("token", t.get("accessToken"));
        resp.put("refreshToken", t.get("refreshToken"));
        resp.put("email", admin.getUseremail());
        resp.put("name", admin.getName());
        resp.put("role", ROLE_STOCK_ADMIN);
        return ResponseEntity.ok(resp);
    }

    // ─────────────────────────────────────────────
    //  MY PROFILE  (STOCK_ADMIN token chahiye)
    // ─────────────────────────────────────────────
    @Operation(summary = "Logged-in stock admin profile")
    @GetMapping("/stock/me")
    public ResponseEntity<Map<String, Object>> me(Principal principal) {
        return respond(service.getProfile(principal != null ? principal.getName() : null));
    }

    // Logout ke liye alag API nahi chahiye: POST /auth/logout pehle se hai (cookies saaf + refresh token revoke)

    private ResponseEntity<Map<String, Object>> respond(Map<String, Object> result) {
        if ("error".equals(result.get("status"))) {
            int code = result.get("code") instanceof Integer c ? c : 400;
            return ResponseEntity.status(code).body(result);
        }
        return ResponseEntity.ok(result);
    }
}