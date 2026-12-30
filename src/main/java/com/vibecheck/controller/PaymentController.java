package com.vibecheck.controller;

import com.vibecheck.entity.Event;
import com.vibecheck.entity.Payment;
import com.vibecheck.entity.Ticket;
import com.vibecheck.entity.User;
import com.vibecheck.repository.EventRepository;
import com.vibecheck.repository.PaymentRepository;
import com.vibecheck.repository.TicketRepository;
import com.vibecheck.service.BusinessException;
import com.vibecheck.service.TicketService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// Simulated checkout: Buy -> /checkout -> /pay -> /receipt. No real payment is made.
@Controller
public class PaymentController {

    private final EventRepository eventRepository;
    private final TicketRepository ticketRepository;
    private final PaymentRepository paymentRepository;
    private final TicketService ticketService;

    public PaymentController(EventRepository eventRepository, TicketRepository ticketRepository,
                             PaymentRepository paymentRepository, TicketService ticketService) {
        this.eventRepository = eventRepository;
        this.ticketRepository = ticketRepository;
        this.paymentRepository = paymentRepository;
        this.ticketService = ticketService;
    }

    @PostMapping("/buy-ticket")
    public String processBuyTicket(@RequestParam Integer eventId, @RequestParam String tierName, RedirectAttributes redirectAttributes) {
        redirectAttributes.addAttribute("eventId", eventId);
        redirectAttributes.addAttribute("tierName", tierName);
        return "redirect:/checkout";
    }

    @PostMapping("/buy-resale")
    public String buyResaleTicket(@RequestParam Integer ticketId, RedirectAttributes redirectAttributes) {
        redirectAttributes.addAttribute("ticketId", ticketId);
        return "redirect:/checkout";
    }

    // A ticketId means a resale purchase; otherwise eventId and tierName are used
    @GetMapping("/checkout")
    public String showCheckout(@RequestParam(required = false) Integer eventId, @RequestParam(required = false) String tierName,
                               @RequestParam(required = false) Integer ticketId, HttpSession session, Model model,
                               RedirectAttributes redirectAttributes) {
        User user = TicketController.attendee(session);
        if (user == null) return "redirect:/login";
        if (ticketId == null && (eventId == null || tierName == null)) return "redirect:/dashboard";

        try {
            Event event;
            double price;
            if (ticketId != null) {
                Ticket ticket = ticketRepository.findById(ticketId).orElseThrow(() -> new BusinessException("Ticket not found."));
                event = eventRepository.findById(ticket.getEventId()).orElseThrow(() -> new BusinessException("Event not found."));
                ticketService.requireResalePurchasable(ticket, event, user.getUserId());
                tierName = ticket.getTierName();
                price = ticketService.askingPrice(ticket, event);
            } else {
                event = eventRepository.findById(eventId).orElseThrow(() -> new BusinessException("Event not found."));
                ticketService.requirePurchasable(event, tierName);
                price = event.priceFor(tierName);
            }
            model.addAttribute("event", event);
            model.addAttribute("tierName", tierName);
            model.addAttribute("ticketId", ticketId);
            model.addAttribute("price", price);
            return "checkout";
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return ticketId != null ? "redirect:/resale-market" : "redirect:/dashboard";
        }
    }

    @PostMapping("/pay")
    public String pay(@RequestParam(required = false) Integer eventId, @RequestParam(required = false) String tierName,
                      @RequestParam(required = false) Integer ticketId, @RequestParam String method, @RequestParam double price,
                      @RequestParam String outcome, HttpSession session, RedirectAttributes redirectAttributes) {
        User user = TicketController.attendee(session);
        if (user == null) return "redirect:/login";
        if (ticketId == null && (eventId == null || tierName == null)) return "redirect:/dashboard";

        boolean approved = "approve".equals(outcome);
        try {
            Payment payment = ticketId != null
                    ? ticketService.buyResale(user.getUserId(), ticketId, method, price, approved)
                    : ticketService.buy(user.getUserId(), eventId, tierName, method, price, approved);
            return "redirect:/receipt/" + payment.getReference();
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return ticketId != null ? "redirect:/resale-market" : "redirect:/dashboard";
        }
    }

    @GetMapping("/receipt/{reference}")
    public String showReceipt(@PathVariable String reference, HttpSession session, Model model) {
        User user = TicketController.attendee(session);
        if (user == null) return "redirect:/login";
        Payment payment = paymentRepository.findByReferenceAndUserId(reference, user.getUserId()).orElse(null);
        if (payment == null) return "redirect:/my-tickets";
        model.addAttribute("payment", payment);
        model.addAttribute("buyerName", user.getName());
        return "receipt";
    }
}
