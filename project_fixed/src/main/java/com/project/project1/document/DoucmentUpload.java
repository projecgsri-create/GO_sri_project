package com.project.project1.document;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import lombok.Data;

import org.springframework.data.mongodb.core.index.Indexed;
import org.bson.types.Binary;

import java.time.LocalDateTime;

@Data
@Document(collection = "document_uploads")
public class DoucmentUpload {

    @Id
    private String id;

    @Indexed
    @Field("email_id")
    private String emailId;

    @Field("uploaded_at")
    private LocalDateTime uploadedAt;

    @Indexed
    @Field("you_want_to_driver")
    private String cityCanyouRide;

    // ── Documents ─────────────────────────────────────────────

    @Field("id_proof")
    private Binary idProof;
    @Field("id_proof_type")
    private String idProofType;
    @Field("id_proof_name")
    private String idProofName;

    @Field("rc")
    private Binary rc;
    @Field("rc_type")
    private String rcType;
    @Field("rc_name")
    private String rcName;

    @Field("insurance")
    private Binary insurance;
    @Field("insurance_type")
    private String insuranceType;
    @Field("insurance_name")
    private String insuranceName;

    @Field("pollution")
    private Binary pollution;
    @Field("pollution_type")
    private String pollutionType;
    @Field("pollution_name")
    private String pollutionName;

    // ── Vehicle photos ────────────────────────────────────────

    @Field("vehicle_photo1")
    private Binary vehiclePhoto1;
    @Field("vehicle_photo2")
    private Binary vehiclePhoto2;
    @Field("vehicle_photo3")
    private Binary vehiclePhoto3;
    @Field("vehicle_photo4")
    private Binary vehiclePhoto4;

    // ── Verification fields (NAYE) ────────────────────────────

    // "PENDING" | "APPROVED" | "REJECTED"
    @Field("verification_status")
    private String verificationStatus = "PENDING";

    // Admin ka note / reason
    @Field("verification_remark")
    private String verificationRemark;

    // Kab verify/reject kiya
    @Field("verified_at")
    private LocalDateTime verifiedAt;

    @Transient
    private String captainName;

    public int getUploadedFilesCount() {
        int count = 0;
        if (idProof != null) count++;
        if (rc != null) count++;
        if (insurance != null) count++;
        if (pollution != null) count++;
        if (vehiclePhoto1 != null) count++;
        if (vehiclePhoto2 != null) count++;
        if (vehiclePhoto3 != null) count++;
        if (vehiclePhoto4 != null) count++;
        return count;
    }
}
