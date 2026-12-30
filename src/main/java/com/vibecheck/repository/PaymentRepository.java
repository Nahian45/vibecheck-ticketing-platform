package com.vibecheck.repository;

import com.vibecheck.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Integer> {
    Optional<Payment> findByReferenceAndUserId(String reference, Integer userId);
    List<Payment> findTop100ByEventIdInOrderByCreatedAtDesc(List<Integer> eventIds);
    List<Payment> findByUserIdOrderByPaymentIdDesc(Integer userId);
    Optional<Payment> findFirstByTicketIdAndUserIdAndStatusOrderByPaymentIdDesc(Integer ticketId, Integer userId, String status);
}
