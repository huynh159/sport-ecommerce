package com.smart.sport.repository;

import com.smart.sport.entity.PaymentTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Integer> {
    boolean existsByTxnRef(String txnRef);
}
