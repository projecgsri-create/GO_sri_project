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
    private String vechile_number;

    // ── Documents ─────────────────────────────────────────────

    @Field("id_proof1")
    private Binary idProof1;
    @Field("id_proof_type1")
    private String idProofType1;
    @Field("id_proof_name1")
    private String idProofName1;

    
    @Field("id_proof2")
    private Binary idProof2;
    @Field("id_proof_type2")
    private String idProofType2;
    @Field("id_proof_name2")
    private String idProofName2;

    @Field("rc1")
    private Binary rc1;
    @Field("rc_type")
    private String rcType1;
    @Field("rc_name")
    private String rcName1;

     @Field("rc2")
    private Binary rc2;
    @Field("rc_type2")
    private String rcType2;
    @Field("rc_name2")
    private String rcName2;

    @Field("insurance1")
    private Binary insurance1;
    @Field("insurance_type1")
    private String insuranceType1;
    @Field("insurance_name1")
    private String insuranceName1;


    @Field("insurance2")
    private Binary insurance2;
    @Field("insurance_type2")
    private String insuranceType2;
    @Field("insurance_name2")
    private String insuranceName2;

    @Field("licence1")
    private Binary licence1;
    @Field("licence_type1")
    private String licenceType1;
    @Field("licence_name1")
    private String licenceName1;

     @Field("licence2")
    private Binary licence2;
    @Field("licence_type2")
    private String licenceType2;
    @Field("licence_name2")
    private String licenceName2;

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
        if (idProof1 != null) count++;
        if (idProof2 != null) count++;
        if (rc1 != null) count++;
        if (rc2 != null) count++;
        if (insurance1 != null) count++;
        if (insurance2 != null) count++;
        if (licence1 != null) count++;
        if (licence2 != null) count++;
        if (vehiclePhoto1 != null) count++;
        if (vehiclePhoto2 != null) count++;
        if (vehiclePhoto3 != null) count++;
        if (vehiclePhoto4 != null) count++;
        return count;
    }
}
