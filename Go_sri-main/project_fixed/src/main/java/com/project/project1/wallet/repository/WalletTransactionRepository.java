package com.project.project1.wallet.repository;

import com.project.project1.wallet.entity.WalletTransactionEntity;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface WalletTransactionRepository extends MongoRepository<WalletTransactionEntity, String> {
    List<WalletTransactionEntity> findBySenderEmailOrderByTimestampDesc(String senderEmail);
    List<WalletTransactionEntity> findByReceiverEmailOrderByTimestampDesc(String receiverEmail);
    List<WalletTransactionEntity> findByReceiverEmailAndSenderEmailAndRoleOrderByTimestampDesc(String receiverEmail, String senderEmail, String role);
    List<WalletTransactionEntity> findByReceiverEmailAndSenderEmailAndRoleIsNullOrderByTimestampDesc(String receiverEmail, String senderEmail);
    List<WalletTransactionEntity> findByReceiverEmailAndSenderEmailNotOrderByTimestampDesc(String receiverEmail, String senderEmail);
}
