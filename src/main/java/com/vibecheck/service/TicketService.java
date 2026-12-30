package com.vibecheck.service;

import com.vibecheck.entity.Event;
import com.vibecheck.entity.Payment;
import com.vibecheck.entity.Ticket;
import com.vibecheck.repository.EventRepository;
import com.vibecheck.repository.PaymentRepository;
import com.vibecheck.repository.TicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;

// All rules for buying, reselling and checking in tickets.
// Each public method is one transaction and locks the rows it changes.
@Service
public class TicketService {

    public static final int RESALE_MIN_DAYS = 3;
    public static final double RESALE_MAX_MARKUP = 1.10;
    public static final Set<String> PAYMENT_METHODS = Set.of("Card", "bKash", "Nagad");

    private final EventRepository eventRepository;
    private final TicketRepository ticketRepository;
    private final PaymentRepository paymentRepository;

    public TicketService(EventRepository eventRepository, TicketRepository ticketRepository, PaymentRepository paymentRepository) {
        this.eventRepository = eventRepository;
        this.ticketRepository = ticketRepository;
        this.paymentRepository = paymentRepository;
    }

    // --- RULES ---

    public boolean isResaleOpen(Event event) {
        return ChronoUnit.DAYS.between(LocalDate.now(), event.getEventDate()) >= RESALE_MIN_DAYS;
    }

    // Tickets sold before face_price existed fall back to the event's current price
    public double facePrice(Ticket ticket, Event event) {
        Double price = ticket.getFacePrice() != null ? ticket.getFacePrice() : event.priceFor(ticket.getTierName());
        return price == null ? 0.0 : price;
    }

    public double maxResalePrice(Ticket ticket, Event event) {
        return Math.floor(facePrice(ticket, event) * RESALE_MAX_MARKUP + 1e-6);
    }

    public double askingPrice(Ticket ticket, Event event) {
        return ticket.getResalePrice() != null ? ticket.getResalePrice() : facePrice(ticket, event);
    }

    public void requirePurchasable(Event event, String tierName) {
        Integer available = switch (tierName) {
            case "Regular" -> event.getRegularAvailable();
            case "VIP" -> event.getVipAvailable();
            default -> throw new BusinessException("Unknown ticket tier.");
        };
        if (event.isPast()) throw new BusinessException("This event has already ended.");
        if (available == null || available <= 0) throw new BusinessException("Sorry, that ticket tier is sold out!");
    }

    public void requireResalePurchasable(Ticket ticket, Event event, Integer buyerId) {
        if (!Boolean.TRUE.equals(ticket.getIsForResale()) || !"Pending".equals(ticket.getCheckInStatus())) {
            throw new BusinessException("This ticket is no longer for sale.");
        }
        if (ticket.getUserId().equals(buyerId)) throw new BusinessException("You cannot buy your own ticket!");
        if (!isResaleOpen(event)) throw new BusinessException("Resale has closed for this event.");
    }

    // --- BUYING ---

    @Transactional
    public Payment buy(Integer userId, Integer eventId, String tierName, String method, double shownPrice, boolean approved) {
        Event event = eventRepository.findForUpdate(eventId)
                .orElseThrow(() -> new BusinessException("Event not found."));
        requirePurchasable(event, tierName);
        double price = event.priceFor(tierName);
        requireSamePrice(price, shownPrice);

        Payment payment = newPayment(userId, event, tierName, "Primary", method, price, approved);
        if (approved) {
            if (tierName.equals("VIP")) event.setVipAvailable(event.getVipAvailable() - 1);
            else event.setRegularAvailable(event.getRegularAvailable() - 1);

            Ticket ticket = new Ticket();
            ticket.setEventId(eventId);
            ticket.setUserId(userId);
            ticket.setTierName(tierName);
            ticket.setQrCode(newQrCode());
            ticket.setCheckInStatus("Pending");
            ticket.setFacePrice(price);
            payment.setTicketId(ticketRepository.save(ticket).getTicketId());
        }
        return paymentRepository.save(payment);
    }

    @Transactional
    public Payment buyResale(Integer buyerId, Integer ticketId, String method, double shownPrice, boolean approved) {
        Ticket ticket = lockTicket(ticketId);
        Event event = eventOf(ticket);
        requireResalePurchasable(ticket, event, buyerId);
        double price = askingPrice(ticket, event);
        requireSamePrice(price, shownPrice);

        Payment payment = newPayment(buyerId, event, ticket.getTierName(), "Resale", method, price, approved);
        payment.setTicketId(ticketId);
        if (approved) {
            ticket.setUserId(buyerId);
            ticket.setIsForResale(false);
            ticket.setResalePrice(null);
            ticket.setQrCode(newQrCode()); // The seller's old QR code stops working
        }
        return paymentRepository.save(payment);
    }

    // --- RESALE LISTINGS ---

    @Transactional
    public void listForResale(Integer userId, Integer ticketId, double price) {
        Ticket ticket = lockOwnTicket(userId, ticketId);
        Event event = eventOf(ticket);
        if (!"Pending".equals(ticket.getCheckInStatus())) throw new BusinessException("Cannot resell a checked-in ticket.");
        if (!isResaleOpen(event)) {
            throw new BusinessException("Too late! Events must be at least 3 days away to resell tickets.");
        }
        double max = maxResalePrice(ticket, event);
        // Written this way round so that NaN is rejected too
        if (!(price >= 0 && price <= max)) {
            throw new BusinessException("Resale price must be between 0 and " + (long) max + " (110% of the original price).");
        }
        ticket.setResalePrice(Math.round(price * 100) / 100.0);
        ticket.setIsForResale(true);
    }

    @Transactional
    public void cancelResale(Integer userId, Integer ticketId) {
        Ticket ticket = lockOwnTicket(userId, ticketId);
        if (!Boolean.TRUE.equals(ticket.getIsForResale())) throw new BusinessException("This ticket is not listed.");
        ticket.setIsForResale(false);
        ticket.setResalePrice(null);
    }

    // --- ORGANIZER ---

    @Transactional
    public void checkIn(Integer organizerId, String qrCode) {
        Ticket ticket = ticketRepository.findByQrCodeForUpdate(qrCode)
                .orElseThrow(() -> new BusinessException("Invalid QR Code. No ticket found."));
        if (!eventOf(ticket).getOrganizerId().equals(organizerId)) {
            throw new BusinessException("Unauthorized: That ticket belongs to a different organizer's event.");
        }
        if ("Checked-In".equals(ticket.getCheckInStatus())) {
            throw new BusinessException("Ticket " + qrCode + " has already been used!");
        }
        ticket.setCheckInStatus("Checked-In");
        ticket.setIsForResale(false); // A used ticket must leave the resale market
        ticket.setResalePrice(null);
    }

    // Removes the event and its tickets, and refunds each current ticket holder (simulated)
    @Transactional
    public void deleteEvent(Integer organizerId, Integer eventId) {
        Event event = lockOwnEvent(organizerId, eventId);
        for (Ticket ticket : ticketRepository.findByEventId(eventId)) {
            paymentRepository.findFirstByTicketIdAndUserIdAndStatusOrderByPaymentIdDesc(
                    ticket.getTicketId(), ticket.getUserId(), "Success").ifPresent(p -> p.setStatus("Refunded"));
            ticketRepository.delete(ticket);
        }
        eventRepository.delete(event);
    }

    @Transactional
    public void updateEvent(Integer organizerId, Integer eventId, Event form) {
        Event event = lockOwnEvent(organizerId, eventId);
        int regularSold = event.getRegularCapacity() - event.getRegularAvailable();
        int vipSold = orZero(event.getVipCapacity()) - orZero(event.getVipAvailable());
        int vipCapacity = orZero(form.getVipCapacity());
        if (form.getRegularCapacity() < regularSold || vipCapacity < vipSold) {
            throw new BusinessException("Capacity cannot be lower than tickets already sold ("
                    + regularSold + " Regular, " + vipSold + " VIP).");
        }
        event.setTitle(form.getTitle());
        event.setDescription(form.getDescription());
        event.setEventDate(form.getEventDate());
        event.setVenue(form.getVenue());
        event.setCategory(form.getCategory());
        event.setImageUrl(form.getImageUrl());
        event.setRegularPrice(form.getRegularPrice());
        event.setRegularCapacity(form.getRegularCapacity());
        event.setRegularAvailable(form.getRegularCapacity() - regularSold);
        event.setVipPrice(vipCapacity > 0 ? form.getVipPrice() : Double.valueOf(0.0));
        event.setVipCapacity(vipCapacity);
        event.setVipAvailable(vipCapacity - vipSold);
    }

    // --- HELPERS ---

    private Ticket lockTicket(Integer ticketId) {
        return ticketRepository.findForUpdate(ticketId).orElseThrow(() -> new BusinessException("Ticket not found."));
    }

    private Ticket lockOwnTicket(Integer userId, Integer ticketId) {
        Ticket ticket = lockTicket(ticketId);
        if (!ticket.getUserId().equals(userId)) throw new BusinessException("Ticket not found.");
        return ticket;
    }

    private Event lockOwnEvent(Integer organizerId, Integer eventId) {
        return eventRepository.findForUpdate(eventId).filter(e -> e.getOrganizerId().equals(organizerId))
                .orElseThrow(() -> new BusinessException("Event not found."));
    }

    private Event eventOf(Ticket ticket) {
        return eventRepository.findById(ticket.getEventId())
                .orElseThrow(() -> new BusinessException("This event no longer exists."));
    }

    private Payment newPayment(Integer userId, Event event, String tierName, String type, String method, double amount, boolean approved) {
        if (amount == 0) method = "Free"; // Nothing to pay
        else if (!PAYMENT_METHODS.contains(method)) throw new BusinessException("Choose a valid payment method.");
        Payment payment = new Payment();
        payment.setReference("PAY-" + randomCode(12));
        payment.setUserId(userId);
        payment.setEventId(event.getEventId());
        payment.setEventTitle(event.getTitle());
        payment.setTierName(tierName);
        payment.setType(type);
        payment.setMethod(method);
        payment.setAmount(amount);
        payment.setStatus(approved ? "Success" : "Failed");
        payment.setCreatedAt(LocalDateTime.now());
        return payment;
    }

    private static void requireSamePrice(double actual, double shown) {
        if (Math.abs(actual - shown) > 0.001) {
            throw new BusinessException("The price has changed. Please review it and try again.");
        }
    }

    private static String newQrCode() { return "QR-" + randomCode(8); }

    private static String randomCode(int length) {
        return UUID.randomUUID().toString().replace("-", "").substring(0, length).toUpperCase();
    }

    private static int orZero(Integer value) { return value == null ? 0 : value; }
}
