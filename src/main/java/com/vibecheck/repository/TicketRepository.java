package com.vibecheck.repository;

import com.vibecheck.entity.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, Integer> {
    // We will use this later to show users their purchased tickets in a digital wallet
    List<Ticket> findByUserId(Integer userId);
    // Counts how many tickets exist for a specific event
    int countByEventId(Integer eventId);
    List<Ticket> findByEventId(Integer eventId);
    // Finds a ticket by its exact QR code string
    Ticket findByQrCode(String qrCode);
    List<Ticket> findByIsForResale(Boolean isForResale);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Ticket t where t.ticketId = :id")
    Optional<Ticket> findForUpdate(Integer id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Ticket t where t.qrCode = :qrCode")
    Optional<Ticket> findByQrCodeForUpdate(String qrCode);
}