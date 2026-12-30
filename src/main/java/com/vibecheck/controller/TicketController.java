package com.vibecheck.controller;

import com.vibecheck.entity.Event;
import com.vibecheck.entity.Ticket;
import com.vibecheck.entity.User;
import com.vibecheck.repository.EventRepository;
import com.vibecheck.repository.PaymentRepository;
import com.vibecheck.repository.TicketRepository;
import com.vibecheck.service.BusinessException;
import com.vibecheck.service.QrCodeService;
import com.vibecheck.service.TicketService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

// The attendee's wallet, ticket QR codes and the resale market.
@Controller
public class TicketController {

    private final TicketRepository ticketRepository;
    private final EventRepository eventRepository;
    private final PaymentRepository paymentRepository;
    private final TicketService ticketService;
    private final QrCodeService qrCodeService;

    public TicketController(TicketRepository ticketRepository, EventRepository eventRepository, PaymentRepository paymentRepository,
                            TicketService ticketService, QrCodeService qrCodeService) {
        this.ticketRepository = ticketRepository;
        this.eventRepository = eventRepository;
        this.paymentRepository = paymentRepository;
        this.ticketService = ticketService;
        this.qrCodeService = qrCodeService;
    }

    @GetMapping("/my-tickets")
    public String showMyTickets(HttpSession session, Model model) {
        User user = attendee(session);
        if (user == null) return "redirect:/dashboard";

        List<Ticket> tickets = ticketRepository.findByUserId(user.getUserId());
        Map<Integer, Event> eventMap = eventsOf(tickets);
        tickets = tickets.stream().filter(t -> eventMap.containsKey(t.getEventId())).toList();

        Map<Integer, Boolean> canResellMap = new HashMap<>();
        eventMap.forEach((id, event) -> canResellMap.put(id, ticketService.isResaleOpen(event)));
        Map<Integer, Double> maxPriceMap = new HashMap<>();
        for (Ticket t : tickets) maxPriceMap.put(t.getTicketId(), ticketService.maxResalePrice(t, eventMap.get(t.getEventId())));

        model.addAttribute("tickets", tickets);
        model.addAttribute("eventMap", eventMap);
        model.addAttribute("canResellMap", canResellMap);
        model.addAttribute("maxPriceMap", maxPriceMap);
        model.addAttribute("payments", paymentRepository.findByUserIdOrderByPaymentIdDesc(user.getUserId()));
        return "my-tickets";
    }

    // Only the owner can load the QR image, and not while the ticket is up for sale
    @GetMapping("/ticket-qr/{ticketId}")
    public ResponseEntity<String> showQrCode(@PathVariable Integer ticketId, HttpSession session) {
        User user = attendee(session);
        Ticket ticket = ticketRepository.findById(ticketId).orElse(null);
        if (user == null || ticket == null || !ticket.getUserId().equals(user.getUserId())
                || Boolean.TRUE.equals(ticket.getIsForResale())) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok().header("Content-Type", "image/svg+xml").cacheControl(CacheControl.noStore())
                .body(qrCodeService.toSvg(ticket.getQrCode()));
    }

    @PostMapping("/list-resale")
    public String listForResale(@RequestParam Integer ticketId, @RequestParam double price, HttpSession session,
                                RedirectAttributes redirectAttributes) {
        return walletAction(session, redirectAttributes, "Ticket successfully listed on the Resale Market!",
                user -> ticketService.listForResale(user.getUserId(), ticketId, price));
    }

    @PostMapping("/cancel-resale")
    public String cancelResale(@RequestParam Integer ticketId, HttpSession session, RedirectAttributes redirectAttributes) {
        return walletAction(session, redirectAttributes, "Resale ad canceled! The ticket is back in your wallet.",
                user -> ticketService.cancelResale(user.getUserId(), ticketId));
    }

    @GetMapping("/resale-market")
    public String showResaleMarket(Model model) {
        List<Ticket> listed = ticketRepository.findByIsForResale(true);
        Map<Integer, Event> eventMap = eventsOf(listed);
        List<Ticket> resaleTickets = listed.stream()
                .filter(t -> "Pending".equals(t.getCheckInStatus()))
                .filter(t -> eventMap.containsKey(t.getEventId()) && ticketService.isResaleOpen(eventMap.get(t.getEventId())))
                .toList();
        Map<Integer, Double> priceMap = new HashMap<>();
        for (Ticket t : resaleTickets) priceMap.put(t.getTicketId(), ticketService.askingPrice(t, eventMap.get(t.getEventId())));

        model.addAttribute("resaleTickets", resaleTickets);
        model.addAttribute("eventMap", eventMap);
        model.addAttribute("priceMap", priceMap);
        return "resale-market";
    }

    private interface WalletAction { void run(User user); }

    private String walletAction(HttpSession session, RedirectAttributes redirectAttributes, String success, WalletAction action) {
        User user = attendee(session);
        if (user == null) return "redirect:/dashboard";
        try {
            action.run(user);
            redirectAttributes.addFlashAttribute("successMessage", success);
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/my-tickets";
    }

    private Map<Integer, Event> eventsOf(List<Ticket> tickets) {
        List<Integer> ids = tickets.stream().map(Ticket::getEventId).distinct().toList();
        return eventRepository.findAllById(ids).stream().collect(Collectors.toMap(Event::getEventId, Function.identity()));
    }

    static User attendee(HttpSession session) {
        User user = (User) session.getAttribute("loggedInUser");
        return user != null && "Attendee".equals(user.getRole()) ? user : null;
    }
}
