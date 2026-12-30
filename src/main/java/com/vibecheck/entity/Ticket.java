package com.vibecheck.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "tickets")
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer ticketId;

    @Column(nullable = false)
    private Integer eventId;

    @Column(nullable = false)
    private Integer userId;

    @Column(nullable = false)
    private String tierName; // "Regular" or "VIP"

    public String getTierName() { return tierName; }
    public void setTierName(String tierName) { this.tierName = tierName; }
    @Column(nullable = false, unique = true)
    private String qrCode;

    @Column(nullable = false)
    private String checkInStatus; // e.g., "Pending", "Checked-In"

    // Getters and Setters
    public Integer getTicketId() { return ticketId; }
    public void setTicketId(Integer ticketId) { this.ticketId = ticketId; }
    public Integer getEventId() { return eventId; }
    public void setEventId(Integer eventId) { this.eventId = eventId; }
    public Integer getUserId() { return userId; }
    public void setUserId(Integer userId) { this.userId = userId; }
    public String getQrCode() { return qrCode; }
    public void setQrCode(String qrCode) { this.qrCode = qrCode; }
    public String getCheckInStatus() { return checkInStatus; }
    public void setCheckInStatus(String checkInStatus) { this.checkInStatus = checkInStatus; }
    @Column(name = "is_for_resale", columnDefinition = "boolean default false")
    private Boolean isForResale = false;

    // Price originally paid to the organizer. Never changes on resale.
    private Double facePrice;

    // Asking price while the ticket is listed on the resale market
    private Double resalePrice;

    public Double getFacePrice() { return facePrice; }
    public void setFacePrice(Double facePrice) { this.facePrice = facePrice; }
    public Double getResalePrice() { return resalePrice; }
    public void setResalePrice(Double resalePrice) { this.resalePrice = resalePrice; }

    public Boolean getIsForResale() { return isForResale; }
    public void setIsForResale(Boolean isForResale) { this.isForResale = isForResale; }
}