package com.project.project1.document;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.bson.types.Binary;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import java.io.IOException;
import org.springframework.web.multipart.MultipartFile;

@Service
public class DocumentServies {

    @Autowired
    private DocumentUploadRepository documentRepository;

    @Autowired
    private MongoTemplate mongoTemplate;

    // ── Save all uploaded files ───────────────────────────────
    private boolean isPresent(MultipartFile f) {
        return f != null && !f.isEmpty();
    }

    // email se purana document lao, nahi hai to naya banao
    private DoucmentUpload getOrCreate(String email) {
        return documentRepository.findTopByEmailIdOrderByUploadedAtDesc(email.trim())
                .orElseGet(() -> {
                    DoucmentUpload d = new DoucmentUpload();
                    d.setEmailId(email.trim());
                    return d;
                });
    }

    private void markPending(DoucmentUpload doc) {
        doc.setUploadedAt(LocalDateTime.now());
        doc.setVerificationStatus("PENDING");
        doc.setVerificationRemark(null);
        doc.setVerifiedAt(null);
    }

    // ===== API 1: documents =====
    public String SaveDocument(
            String email, String cityCanyouRide,
            MultipartFile idProof, MultipartFile rc,
            MultipartFile insurance, MultipartFile pollution) {
        try {
            DoucmentUpload doc = getOrCreate(email);

            if (cityCanyouRide != null && !cityCanyouRide.trim().isEmpty()) {
                doc.setCityCanyouRide(cityCanyouRide.trim());
            }

            if (isPresent(idProof)) {
                doc.setIdProof(new Binary(idProof.getBytes()));
                doc.setIdProofType(idProof.getContentType());
                doc.setIdProofName(idProof.getOriginalFilename());
            }
            if (isPresent(rc)) {
                doc.setRc(new Binary(rc.getBytes()));
                doc.setRcType(rc.getContentType());
                doc.setRcName(rc.getOriginalFilename());
            }
            if (isPresent(insurance)) {
                doc.setInsurance(new Binary(insurance.getBytes()));
                doc.setInsuranceType(insurance.getContentType());
                doc.setInsuranceName(insurance.getOriginalFilename());
            }
            if (isPresent(pollution)) {
                doc.setPollution(new Binary(pollution.getBytes()));
                doc.setPollutionType(pollution.getContentType());
                doc.setPollutionName(pollution.getOriginalFilename());
            }

            markPending(doc);
            documentRepository.save(doc);
            return "SUCCESS";
        } catch (IOException e) {
            return "ERROR: " + e.getMessage();
        }
    }

    // ===== API 2: vehicle images =====
    public String SaveImages(
            String email,
            MultipartFile photo1, MultipartFile photo2,
            MultipartFile photo3, MultipartFile photo4) {
        try {
            DoucmentUpload doc = getOrCreate(email);

            if (isPresent(photo1))
                doc.setVehiclePhoto1(new Binary(photo1.getBytes()));
            if (isPresent(photo2))
                doc.setVehiclePhoto2(new Binary(photo2.getBytes()));
            if (isPresent(photo3))
                doc.setVehiclePhoto3(new Binary(photo3.getBytes()));
            if (isPresent(photo4))
                doc.setVehiclePhoto4(new Binary(photo4.getBytes()));

            markPending(doc);
            documentRepository.save(doc);
            return "SUCCESS";
        } catch (IOException e) {
            return "ERROR: " + e.getMessage();
        }
    }

    // ── Fetch by MongoDB _id ──────────────────────────────────
    public Optional<DoucmentUpload> getById(String id) {
        return documentRepository.findById(id);
    }

    // ── Fetch latest by email ─────────────────────────────────
    public Optional<DoucmentUpload> getLatestByEmail(String email) {
        return documentRepository.findTopByEmailIdOrderByUploadedAtDesc(email.trim());
    }

    // ── Fetch all metadata (Admin ke liye — no binary) ────────
    public List<DoucmentUpload> getAllMetadata() {
        Query query = new Query();
        query.fields()
                .include("email_id")
                .include("uploaded_at")
                .include("you_want_to_driver")
                .include("id_proof_name")
                .include("rc_name")
                .include("insurance_name")
                .include("pollution_name")
                .include("verification_status")
                .include("verification_remark")
                .include("verified_at");
        return mongoTemplate.find(query, DoucmentUpload.class);
    }

    // ── Fetch APPROVED documents only (document-verify.html ke liye) ──
    public List<DoucmentUpload> getApprovedDocuments() {
        Query query = new Query(
                Criteria.where("verification_status").is("APPROVED"));
        query.fields()
                .include("emailId")
                .include("uploadedAt")
                .include("idProofName")
                .include("rcName")
                .include("insuranceName")
                .include("pollutionName")
                .include("verificationStatus")
                .include("verifiedAt");
        return mongoTemplate.find(query, DoucmentUpload.class);
    }

    // ── VERIFY ya REJECT karo ─────────────────────────────────
    public boolean verifyDocument(String email, String status, String remark) {
        if (!status.equals("APPROVED") && !status.equals("REJECTED"))
            return false;
        Query query = new Query(Criteria.where("email_id").is(email.trim()));
        Update update = new Update()
                .set("verification_status", status)
                .set("verification_remark", remark != null ? remark.trim() : "")
                .set("verified_at", LocalDateTime.now());
        mongoTemplate.updateMulti(query, update, DoucmentUpload.class);
        return true;
    }

    // ── Check already uploaded ────────────────────────────────
    public boolean alreadyUploaded(String email) {
        return documentRepository.existsByEmailId(email.trim());
    }

}
