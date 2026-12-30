package com.vibecheck.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@Entity
@Table(name = "events")
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer eventId;

    @Column(nullable = false)
    private Integer organizerId;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description; // NEW: For the details page

    @Column(nullable = false)
    private LocalDate eventDate;

    @Column(nullable = false)
    private String venue;

    @Column(nullable = false)
    private String category;

    @Column(nullable = false)
    private String imageUrl;

    // --- REGULAR TIER ---
    @Column(nullable = false)
    private Double regularPrice;

    @Column(nullable = false)
    private Integer regularCapacity; // Total allowed

    @Column(nullable = false)
    private Integer regularAvailable; // Current remaining

    // --- VIP TIER (Optional) ---
    private Double vipPrice;
    private Integer vipCapacity;
    private Integer vipAvailable;

    public boolean isPast() { return eventDate.isBefore(LocalDate.now()); }

    // Negative once the event is over
    public long getDaysUntil() { return ChronoUnit.DAYS.between(LocalDate.now(), eventDate); }

    public boolean isFree() { return regularPrice == 0; }

    // Dashboard filters: "today", "week" (the next 7 days) or "free". Anything else matches every event.
    public boolean matches(String filter) {
        return switch (filter == null ? "" : filter) {
            case "today" -> getDaysUntil() == 0;
            case "week" -> getDaysUntil() >= 0 && getDaysUntil() < 7;
            case "free" -> isFree() && !isPast();
            default -> true;
        };
    }

    public Double priceFor(String tierName) {
        return "VIP".equals(tierName) ? vipPrice : regularPrice;
    }

    // Getters and Setters
    public Integer getEventId() { return eventId; }
    public void setEventId(Integer eventId) { this.eventId = eventId; }
    public Integer getOrganizerId() { return organizerId; }
    public void setOrganizerId(Integer organizerId) { this.organizerId = organizerId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalDate getEventDate() { return eventDate; }
    public void setEventDate(LocalDate eventDate) { this.eventDate = eventDate; }
    public String getVenue() { return venue; }
    public void setVenue(String venue) { this.venue = venue; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public Double getRegularPrice() { return regularPrice; }
    public void setRegularPrice(Double regularPrice) { this.regularPrice = regularPrice; }
    public Integer getRegularCapacity() { return regularCapacity; }
    public void setRegularCapacity(Integer regularCapacity) { this.regularCapacity = regularCapacity; }
    public Integer getRegularAvailable() { return regularAvailable; }
    public void setRegularAvailable(Integer regularAvailable) { this.regularAvailable = regularAvailable; }

    public Double getVipPrice() { return vipPrice; }
    public void setVipPrice(Double vipPrice) { this.vipPrice = vipPrice; }
    public Integer getVipCapacity() { return vipCapacity; }
    public void setVipCapacity(Integer vipCapacity) { this.vipCapacity = vipCapacity; }
    public Integer getVipAvailable() { return vipAvailable; }
    public void setVipAvailable(Integer vipAvailable) { this.vipAvailable = vipAvailable; }
}