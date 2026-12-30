package com.vibecheck.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

// A simulated payment. No real money moves and no card or wallet details are stored.
@Entity
@Table(name = "payments")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer paymentId;

    @Column(nullable = false, unique = true)
    private String reference;

    @Column(nullable = false)
    private Integer userId; // The buyer

    @Column(nullable = false)
    private Integer eventId;

    private Integer ticketId; // Null when a first-hand purchase fails

    @Column(nullable = false)
    private String eventTitle; // Copied so receipts survive event deletion

    @Column(nullable = false)
    private String tierName;

    @Column(nullable = false)
    private String type; // "Primary" or "Resale"

    @Column(nullable = false)
    private String method; // "Card", "bKash", "Nagad" or "Free"

    @Column(nullable = false)
    private Double amount;

    @Column(nullable = false)
    private String status; // "Success", "Failed" or "Refunded"

    @Column(nullable = false)
    private LocalDateTime createdAt;

    public Integer getPaymentId() { return paymentId; }
    public void setPaymentId(Integer paymentId) { this.paymentId = paymentId; }
    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }
    public Integer getUserId() { return userId; }
    public void setUserId(Integer userId) { this.userId = userId; }
    public Integer getEventId() { return eventId; }
    public void setEventId(Integer eventId) { this.eventId = eventId; }
    public Integer getTicketId() { return ticketId; }
    public void setTicketId(Integer ticketId) { this.ticketId = ticketId; }
    public String getEventTitle() { return eventTitle; }
    public void setEventTitle(String eventTitle) { this.eventTitle = eventTitle; }
    public String getTierName() { return tierName; }
    public void setTierName(String tierName) { this.tierName = tierName; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getMethod() { return method; }
    public void setMethod(String method) { this.method = method; }
    public Double getAmount() { return amount; }
    public void setAmount(Double amount) { this.amount = amount; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
