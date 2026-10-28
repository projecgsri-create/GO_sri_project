package com.project.project1.document;

import com.project.project1.jwt.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.bson.types.Binary;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Optional;
import java.util.Map;
import java.util.HashMap;
import java.util.stream.Collectors;

import com.project.project1.Captaineverify_onSecond_app.CaptioneVerifyService;
import com.project.project1.Captaineverify_onSecond_app.CaptoineVerifyEntity;
import com.project.project1.captain.Captain;
import com.project.project1.captain.CaptainRepository;

// ── Swagger / OpenAPI imports ──────────────────────────────────────────────
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

// ── NOTE: @Controller rakha hai taaki HTML (Thymeleaf) views bhi kaam karein.
//         JSON wale REST endpoints @ResponseBody ke saath clearly mark hain.
//         Swagger ke liye JSON endpoints @Operation se annotate hain;
//         HTML-returning methods @Hidden se hide hain.
// ──────────────────────────────────────────────────────────────────────────
@Controller
@Tag(name = "Document APIs", description = "Document upload, verification, status aur admin management ke endpoints")
public class DoucmentController {

    @Autowired
    private DocumentServies documentServies;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private CaptioneVerifyService captaineVerifyService;

    @Autowired
    private CaptainRepository captainRepository;

    @Autowired
    private com.project.project1.captainLocation.CaptainLocationService captainLocationService;

    // ═══════════════════════════════════════════════════════════
    // HELPER — JWT cookie se email nikalo
    // Pehle JWT cookie check karo, phir Authorization header
    // ═══════════════════════════════════════════════════════════
    private String getEmailFromRequest(HttpServletRequest request) {
        if (request == null)
            return null;
        // 1) JWT cookie se nikalo
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if ("jwt".equals(cookie.getName())) {
                    String token = cookie.getValue();
                    if (jwtUtil.validateToken(token)) {
                        return jwtUtil.extractEmail(token);
                    }
                }
            }
        }
        // 2) Authorization header se nikalo
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            if (jwtUtil.validateToken(token)) {
                return jwtUtil.extractEmail(token);
            }
        }
        return null; // Not logged in
    }

    // ═══════════════════════════════════════════════════════════
    // HELPER — Admin hai ya normal user?
    // Spring Security session check karta hai (Admin ka formLogin)
    // ═══════════════════════════════════════════════════════════
    private boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated())
            return false;
        return auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }

    // ═══════════════════════════════════════════════════════════
    // /uploads/metadata  (HTML page — Swagger mein hide)
    //
    // ADMIN → sabke documents dikhao + Verify/Reject button
    // USER  → sirf apna ek document dikhao (JWT se email nikalo)
    // NO LOGIN → login page pe bhejo
    // ═══════════════════════════════════════════════════════════
    @Hidden
    @GetMapping("/uploads/metadata")
   @Operation(
        summary = "get the meta data of captaine ",
        description = "Captain ka meta data " )
        
    public String viewMetadata(HttpServletRequest request, Model model) {

        // ── Admin check (Spring Security session) ──
        if (isAdmin()) {
            model.addAttribute("uploads", documentServies.getAllMetadata());
            model.addAttribute("isAdmin", true);
            return "metadata-list";
        }

        // ── Normal user — JWT se email nikalo ──
        String email = getEmailFromRequest(request);

        if (email == null) {
            // Login nahi hai → login page pe bhejo
            return "redirect:/CaptainLoginpage.html";
        }

        // Sirf apna document dikhao
        Optional<DoucmentUpload> doc = documentServies.getLatestByEmail(email);

        model.addAttribute("isAdmin", false);
        model.addAttribute("loggedInEmail", email);

        if (doc.isPresent()) {
            // Ek item ki list banao taaki same HTML template kaam kare
            model.addAttribute("uploads", List.of(doc.get()));
            model.addAttribute("hasDocument", true);
        } else {
            model.addAttribute("uploads", List.of());
            model.addAttribute("hasDocument", false);
        }

        return "metadata-list";
    }

    // ── File serve karo (email + type) ───────────────────────
    @Operation(
        summary = "Document file serve karo",
        description = "Captain ka specific document file (idproof, rc, insurance, pollution, photo1-4) return karta hai. " +
                      "Rider/Captain apna khud ka document dekh sakta hai; Admin sabka dekh sakta hai.",
        security = @SecurityRequirement(name = "Bearer Authentication")
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "File successfully return hui"),
        @ApiResponse(responseCode = "403", description = "Access Denied — sirf apna document dekh sakte ho"),
        @ApiResponse(responseCode = "404", description = "Document nahi mila")
    })
    @GetMapping("/document/file")
    @ResponseBody
    public ResponseEntity<?> serveFileByEmail(
            @Parameter(description = "Captain ka email", required = true, example = "captain@example.com")
            @RequestParam("email") String email,
            @Parameter(description = "Document type: idproof | rc | insurance | pollution | photo1 | photo2 | photo3 | photo4",
                       required = true, example = "idproof")
            @RequestParam("type") String type) {
        String loggedInEmail = getLoggedInUserEmail();
        if (loggedInEmail == null || (!loggedInEmail.equalsIgnoreCase(email.trim()) && !isAdmin())) {
            return ResponseEntity.status(403).body("Access denied: Not authorized");
        }
        Optional<DoucmentUpload> opt = documentServies.getLatestByEmail(email.trim());
        if (opt.isEmpty())
            return ResponseEntity.notFound().build();
        return buildFileResponse(opt.get(), type);
    }

    // ── Document detail page (Admin/Captain view) — HTML page ─────────────
    @Hidden
    @GetMapping("/document/view")
    public String viewDocuments(@RequestParam("email") String email, Model model) {
        String loggedInEmail = getLoggedInUserEmail();
        if (loggedInEmail == null || (!loggedInEmail.equalsIgnoreCase(email.trim()) && !isAdmin())) {
            return "redirect:/CaptainLoginpage.html?error=unauthorized";
        }
        Optional<DoucmentUpload> doc = documentServies.getLatestByEmail(email.trim());
        if (doc.isPresent()) {
            populateCaptainName(doc.get());
            model.addAttribute("doc", doc.get());
            model.addAttribute("found", true);
        } else {
            model.addAttribute("found", false);
            model.addAttribute("email", email);
        }
        return "document-view";
    }

    // ── ADMIN: Verify ya Reject ───────────────────────────────
    @Operation(
        summary = "🔐 [ADMIN] Document Verify ya Reject karo",
        description = "Sirf Admin access kar sakta hai. Captain ka document APPROVED ya REJECTED karta hai. " +
                      "Captain_verify collection aur captain_locations bhi sync hote hain. " +
                      "Admin session (formLogin) se authenticate hona zaroori hai.",
        security = @SecurityRequirement(name = "Bearer Authentication")
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Document successfully verify/reject hua — document-view page return hota hai"),
        @ApiResponse(responseCode = "403", description = "Access Denied — sirf ADMIN kar sakta hai")
    })
    @PostMapping("/document/verify")
    @PreAuthorize("hasRole('ADMIN')")
    public String verifyDocument(
            @Parameter(description = "Captain ka email jiska document verify karna hai", required = true)
            @RequestParam("email") String email,
            @Parameter(description = "Status: APPROVED ya REJECTED", required = true, example = "APPROVED")
            @RequestParam("status") String status,
            @Parameter(description = "Optional remark/reason for rejection", example = "Documents unclear")
            @RequestParam(value = "remark", defaultValue = "") String remark,
            Model model) {

        boolean done = documentServies.verifyDocument(email, status, remark);

        if (done) {
            model.addAttribute("verifyMsg",
                    "APPROVED".equals(status)
                            ? "✅ Document APPROVED kar diya gaya!"
                            : "❌ Document REJECTED kar diya gaya!");

            boolean isApproved = "APPROVED".equalsIgnoreCase(status);

            // 1. Sync Capatine_verify collection
            Optional<Captain> riderOpt = captainRepository.findByUseremail(email.trim());
            CaptoineVerifyEntity captaineverification = new CaptoineVerifyEntity();
            if (riderOpt.isPresent()) {
                Captain rider = riderOpt.get();
                captaineverification.setUsername(rider.getUserName());
                captaineverification.setMobileno(rider.getPhone_no());
            } else {
                captaineverification.setUsername(email.split("@")[0]);
                captaineverification.setMobileno("");
            }
            captaineverification.setStatus(isApproved ? "APPROVED" : "REJECTED");
            captaineverification.setEmail(email.trim());
            captaineVerifyService.sevalldata(captaineverification);

            // 2. Sync captain_locations collection & docCache
            captainLocationService.updateDocumentApprovalStatus(email.trim(), isApproved);
        } else {
            model.addAttribute("verifyMsg", "⚠️ Kuch galat hua, dobara try karo.");
        }

        Optional<DoucmentUpload> doc = documentServies.getLatestByEmail(email.trim());
        if (doc.isPresent()) {
            populateCaptainName(doc.get());
            model.addAttribute("doc", doc.get());
            model.addAttribute("found", true);
        } else {
            model.addAttribute("found", false);
            model.addAttribute("email", email);
        }
        return "document-view";
    }

    // ── User: apna status check karo — HTML page ─────────────
    @Hidden
    @GetMapping("/document/status")
    public String checkStatus(@RequestParam("email") String email, HttpServletRequest request, Model model) {
        String loggedInEmail = getLoggedInUserEmail(request);
        if (loggedInEmail == null || (!loggedInEmail.equalsIgnoreCase(email.trim()) && !isAdmin())) {
            return "redirect:/CaptainLoginpage.html?error=unauthorized";
        }
        Optional<DoucmentUpload> doc = documentServies.getLatestByEmail(email.trim());
        if (doc.isPresent()) {
            model.addAttribute("doc", doc.get());
            model.addAttribute("found", true);
        } else {
            model.addAttribute("found", false);
            model.addAttribute("email", email);
        }
        return "document-status";
    }

    // ── JSON API — approved documents ────────────────────────
    @Operation(
        summary = "Approved documents ki list lo",
        description = "Sabhi approved captains ke documents return karta hai. CAPTAIN ya ADMIN access kar sakta hai.",
        security = @SecurityRequirement(name = "Bearer Authentication")
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Approved documents ki list"),
        @ApiResponse(responseCode = "401", description = "Unauthorized — JWT token chahiye")
    })
    @GetMapping("/document/approved")
    @ResponseBody
    public List<DoucmentUpload> getApprovedDocuments() {
        return documentServies.getApprovedDocuments();
    }

    // ── Metadata JSON (Admin only) ───────────────────────────
    @Operation(
        summary = "🔐 [ADMIN] Sabhi documents ka metadata JSON mein lo",
        description = "Sirf Admin access kar sakta hai. Sabhi uploaded documents ki list return karta hai " +
                      "including verification status, captain name, upload time etc. " +
                      "Admin session se authenticate hona zaroori hai.",
        security = @SecurityRequirement(name = "Bearer Authentication")
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Sabhi documents ka metadata JSON list"),
        @ApiResponse(responseCode = "403", description = "Access Denied — sirf ADMIN dekh sakta hai")
    })
    @GetMapping("/uploads/metadata/json")
    @ResponseBody
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getAllMetadataJson() {
        List<DoucmentUpload> list = documentServies.getAllMetadata();
        List<Map<String, Object>> responseList = list.stream().map(doc -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", doc.getId());
            m.put("emailId", doc.getEmailId());
            m.put("uploadedAt", doc.getUploadedAt());
            m.put("cityCanyouRide", doc.getVechile_number());
            m.put("idProofName1", doc.getIdProofName1());
            m.put("idProofName2",doc.getIdProofName2());
            m.put("rcName1", doc.getRcName1());
            m.put("rcName2", doc.getRcName2());
            m.put("insuranceName", doc.getInsuranceName1());
            m.put("insuranceName2", doc.getInsuranceName2());
            m.put("pollutionName", doc.getLicence1());
            m.put("pollutionName2", doc.getLicence2());
            m.put("verificationStatus", doc.getVerificationStatus());
            m.put("verificationRemark", doc.getVerificationRemark());
            m.put("verifiedAt", doc.getVerifiedAt());

            String name = "No Name";
            if (doc.getEmailId() != null) {
                Optional<Captain> capOpt = captainRepository.findByUseremail(doc.getEmailId().trim());
                if (capOpt.isPresent()) {
                    name = capOpt.get().getUserName();
                }
            }
            m.put("captainName", name);
            return m;
        }).collect(Collectors.toList());

        return ResponseEntity.ok(responseList);
    }

    // ── Captain Check: get status of documents ───────────────────────
    @Operation(
        summary = "Captain ka document verification status check karo",
        description = "Captain ka document verification status return karta hai. " +
                      "Query param mein email do, ya JWT token se auto-detect hoga. " +
                      "Response: uploaded (boolean), status (NONE/PENDING/APPROVED/REJECTED), message.",
        security = @SecurityRequirement(name = "Bearer Authentication")
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Document status successfully mila"),
        @ApiResponse(responseCode = "401", description = "Unauthorized — email ya JWT token chahiye")
    })
    @GetMapping("/api/captain/document-status")
    @ResponseBody
    public ResponseEntity<?> getCaptainDocumentStatus(
            @Parameter(description = "Captain ka email (optional — JWT se auto-detect hoga)", example = "captain@example.com")
            @RequestParam(value = "email", required = false) String paramEmail,
            HttpServletRequest request) {
        String email = (paramEmail != null && !paramEmail.isBlank()) ? paramEmail.trim() : getEmailFromRequest(request);
        if (email == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "Unauthorized"));
        }
        Optional<DoucmentUpload> docOpt = documentServies.getLatestByEmail(email.trim());
        if (docOpt.isEmpty()) {
            return ResponseEntity.ok(Map.of(
                    "uploaded", false,
                    "status", "NONE",
                    "message", "No documents uploaded. Please upload KYC documents first."));
        }
        DoucmentUpload doc = docOpt.get();
        return ResponseEntity.ok(Map.of(
                "uploaded", true,
                "status", doc.getVerificationStatus() != null ? doc.getVerificationStatus().toUpperCase() : "PENDING",
                "message", "Verification status is " + doc.getVerificationStatus()));
    }

    // ── Admin HTML pages — Swagger mein hide ─────────────────
    @Hidden
    @GetMapping("/document-verify.html")
    public String documentVerify() {
        return "document-verify";
    }

    @Hidden
    @GetMapping("/admin-login.html")
    public String adminLogin() {
        return "admin-login";
    }

    // NOTE: /api/me is defined in BookRideController — returns {email, role}.

    // ── Test endpoint (public) ────────────────────────────────
    @Operation(
        summary = "Test: Sabhi documents fetch karo (Public)",
        description = "Development/testing ke liye — sabhi documents return karta hai bina authentication ke."
    )
    @ApiResponse(responseCode = "200", description = "All documents list ya error message")
    @GetMapping("/api/test/docs")
    @ResponseBody
    public ResponseEntity<?> testDocs() {
        try {
            return ResponseEntity.ok(documentServies.getAllMetadata());
        } catch (Exception e) {
            return ResponseEntity.ok(e.getMessage());
        }
    }

    // ── Common: Binary → ResponseEntity ──────────────────────
    private ResponseEntity<byte[]> buildFileResponse(DoucmentUpload doc, String type) {
        Binary binary;
        String contentType;
        String fileName;
        switch (type) {
            case "idproof" -> {
                binary = doc.getIdProof1();
                contentType = doc.getIdProofType1();
                fileName = doc.getIdProofName1();
            }
            case "idproof2" -> {
                binary = doc.getIdProof2();
                contentType = doc.getIdProofType2();
                fileName = doc.getIdProofName2();
            }
            case "rc1" -> {
                binary = doc.getRc1();
                contentType = doc.getRcType1();
                fileName = doc.getRcName1();
            }
            case "rc2" -> {
                binary = doc.getRc2();
                contentType = doc.getRcType2();
                fileName = doc.getRcName2();
            }
            case "insurance1" -> {
                binary = doc.getInsurance1();
                contentType = doc.getInsuranceType1();
                fileName = doc.getInsuranceName1();
            }
            case "insurance2" -> {
                binary = doc.getInsurance2();
                contentType = doc.getInsuranceType2();
                fileName = doc.getInsuranceName2();
            }
            case "licence1" -> {
                binary = doc.getLicence1();
                contentType = doc.getLicenceType1();
                fileName = doc.getLicenceName1();
            }
            case "licence2" -> {
                binary = doc.getLicence2();
                contentType = doc.getLicenceType2();
                fileName = doc.getLicenceName2();
            }
            case "photo1" -> {
                binary = doc.getVehiclePhoto1();
                contentType = "image/jpeg";
                fileName = "photo1.jpg";
            }
            case "photo2" -> {
                binary = doc.getVehiclePhoto2();
                contentType = "image/jpeg";
                fileName = "photo2.jpg";
            }
            case "photo3" -> {
                binary = doc.getVehiclePhoto3();
                contentType = "image/jpeg";
                fileName = "photo3.jpg";
            }
            case "photo4" -> {
                binary = doc.getVehiclePhoto4();
                contentType = "image/jpeg";
                fileName = "photo4.jpg";
            }
            default -> {
                return ResponseEntity.badRequest().build();
            }
        }
        if (binary == null)
            return ResponseEntity.notFound().build();

        if (fileName == null || fileName.isBlank()) {
            fileName = type;
        }

        // Detect content type from filename extension if needed
        String lowerName = fileName.toLowerCase();
        if (contentType == null || contentType.isBlank() || contentType.equals("application/octet-stream")) {
            if (lowerName.endsWith(".pdf")) contentType = "application/pdf";
            else if (lowerName.endsWith(".png")) contentType = "image/png";
            else if (lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg")) contentType = "image/jpeg";
            else contentType = "application/octet-stream";
        }

        return ResponseEntity.ok()
                .header("Content-Disposition", "inline; filename=\"" + fileName + "\"")
                .header("X-Frame-Options", "SAMEORIGIN")
                .contentType(MediaType.parseMediaType(contentType))
                .body(binary.getData());
    }

    private String getLoggedInUserEmail() {
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        HttpServletRequest request = attrs != null ? attrs.getRequest() : null;
        return getLoggedInUserEmail(request);
    }

    private String getLoggedInUserEmail(HttpServletRequest request) {
        String emailFromReq = getEmailFromRequest(request);
        if (emailFromReq != null) {
            return emailFromReq;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() ||
                auth instanceof org.springframework.security.authentication.AnonymousAuthenticationToken) {
            return null;
        }
        return auth.getName();
    }

    private void populateCaptainName(DoucmentUpload doc) {
        if (doc != null && doc.getEmailId() != null) {
            String name = "GoSri Captain";
            Optional<Captain> capOpt = captainRepository.findByUseremail(doc.getEmailId().trim());
            if (capOpt.isPresent()) {
                name = capOpt.get().getUserName();
            }
            doc.setCaptainName(name);
        }
    }
}
