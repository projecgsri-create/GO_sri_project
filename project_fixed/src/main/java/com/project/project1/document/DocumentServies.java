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
  // ===== PART 1: ID Proof + Licence =====
public String Idproof_data(
        String email, 
        MultipartFile idProof1, MultipartFile idProof2,
        MultipartFile licence1, MultipartFile licence2) {
    try {
        DoucmentUpload doc = getOrCreate(email);

       

        if (isPresent(idProof1)) {
            doc.setIdProof1(new Binary(idProof1.getBytes()));
            doc.setIdProofType1(idProof1.getContentType());
            doc.setIdProofName1(idProof1.getOriginalFilename());
        }
        if (isPresent(idProof2)) {
            doc.setIdProof2(new Binary(idProof2.getBytes()));
            doc.setIdProofType2(idProof2.getContentType());
            doc.setIdProofName2(idProof2.getOriginalFilename());
        }
        if (isPresent(licence1)) {
            doc.setLicence1(new Binary(licence1.getBytes()));
            doc.setLicenceType1(licence1.getContentType());
            doc.setLicenceName1(licence1.getOriginalFilename());
        }
        if (isPresent(licence2)) {
            doc.setLicence2(new Binary(licence2.getBytes()));
            doc.setLicenceType2(licence2.getContentType());
            doc.setLicenceName2(licence2.getOriginalFilename());
        }

        markPending(doc);
        documentRepository.save(doc);
        return "SUCCESS";
    } catch (IOException e) {
        return "ERROR: " + e.getMessage();
    }
}

// ===== PART 2: RC + Insurance =====
public String document_proof(
        String email,
        String vichle_number,
        MultipartFile rc1, MultipartFile rc2,
        MultipartFile insurance1, MultipartFile insurance2) {
    try {
        DoucmentUpload doc = getOrCreate(email);

        if (vichle_number != null && !vichle_number.trim().isEmpty()) {
            doc.setVechile_number(vichle_number.trim());
        }

        if (isPresent(rc1)) {
            doc.setRc1(new Binary(rc1.getBytes()));
            doc.setRcType1(rc1.getContentType());
            doc.setRcName1(rc1.getOriginalFilename());
        }
        if (isPresent(rc2)) {
            doc.setRc2(new Binary(rc2.getBytes()));
            doc.setRcType2(rc2.getContentType());
            doc.setRcName2(rc2.getOriginalFilename());
        }
        if (isPresent(insurance1)) {
            doc.setInsurance1(new Binary(insurance1.getBytes()));
            doc.setInsuranceType1(insurance1.getContentType());
            doc.setInsuranceName1(insurance1.getOriginalFilename());
        }
        if (isPresent(insurance2)) {
            doc.setInsurance2(new Binary(insurance2.getBytes()));
            doc.setInsuranceType2(insurance2.getContentType());
            doc.setInsuranceName2(insurance2.getOriginalFilename());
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
