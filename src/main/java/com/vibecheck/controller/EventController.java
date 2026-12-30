package com.vibecheck.controller;

import com.vibecheck.entity.Event;
import com.vibecheck.entity.Payment;
import com.vibecheck.entity.Ticket;
import com.vibecheck.entity.User;
import com.vibecheck.repository.EventRepository;
import com.vibecheck.repository.PaymentRepository;
import com.vibecheck.repository.TicketRepository;
import com.vibecheck.repository.UserRepository;
import com.vibecheck.service.BusinessException;
import com.vibecheck.service.TicketService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Event pages and everything an organizer does: create, edit, delete, stats and check-in.
@Controller
public class EventController {

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private TicketRepository ticketRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TicketService ticketService;

    // Only these form fields may reach an Event. Without this, a posted eventId
    // could overwrite another organizer's event.
    @InitBinder("event")
    public void limitEventFields(WebDataBinder binder) {
        binder.setAllowedFields("title", "description", "eventDate", "venue", "category", "imageUrl",
                "regularPrice", "regularCapacity", "vipPrice", "vipCapacity");
    }

    @GetMapping("/event/{id}")
    public String showEventDetails(@PathVariable Integer id, Model model) {
        Event event = eventRepository.findById(id).orElse(null);
        if (event == null) return "redirect:/dashboard";
        model.addAttribute("event", event);
        return "event-details";
    }

    @GetMapping("/create-event")
    public String showCreateEventForm(HttpSession session, Model model) {
        if (organizer(session) == null) return "redirect:/dashboard";
        model.addAttribute("event", new Event());
        model.addAttribute("formAction", "/create-event");
        return "create-event";
    }

    @PostMapping("/create-event")
    public String processCreateEvent(@ModelAttribute("event") Event event, BindingResult binding, HttpSession session, Model model) {
        User user = organizer(session);
        if (user == null) return "redirect:/dashboard";

        String error = validate(event, binding);
        if (error != null) return backToForm(model, "/create-event", error);

        event.setOrganizerId(user.getUserId());
        event.setRegularAvailable(event.getRegularCapacity());
        if (event.getVipCapacity() == null || event.getVipCapacity() == 0) {
            event.setVipCapacity(0);
            event.setVipPrice(0.0);
        }
        event.setVipAvailable(event.getVipCapacity());
        eventRepository.save(event);
        return "redirect:/dashboard";
    }

    @GetMapping("/edit-event/{id}")
    public String showEditEventForm(@PathVariable Integer id, HttpSession session, Model model) {
        User user = organizer(session);
        Event event = eventRepository.findById(id).orElse(null);
        if (user == null || event == null || !event.getOrganizerId().equals(user.getUserId())) {
            return "redirect:/organizer-dashboard";
        }
        model.addAttribute("event", event);
        model.addAttribute("formAction", "/edit-event/" + id);
        return "create-event";
    }

    @PostMapping("/edit-event/{id}")
    public String processEditEvent(@PathVariable Integer id, @ModelAttribute("event") Event event, BindingResult binding,
                                   HttpSession session, Model model, RedirectAttributes redirectAttributes) {
        User user = organizer(session);
        if (user == null) return "redirect:/dashboard";

        String error = validate(event, binding);
        if (error == null) {
            try {
                ticketService.updateEvent(user.getUserId(), id, event);
                redirectAttributes.addFlashAttribute("successMsg", "Event updated.");
                return "redirect:/organizer-dashboard";
            } catch (BusinessException e) {
                error = e.getMessage();
            }
        }
        return backToForm(model, "/edit-event/" + id, error);
    }

    @PostMapping("/delete-event")
    public String deleteEvent(@RequestParam Integer eventId, HttpSession session, RedirectAttributes redirectAttributes) {
        User user = organizer(session);
        if (user != null) {
            try {
                ticketService.deleteEvent(user.getUserId(), eventId);
                redirectAttributes.addFlashAttribute("successMessage", "Event deleted. Ticket holders were refunded (simulated).");
            } catch (BusinessException e) {
                redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            }
        }
        return "redirect:/dashboard";
    }

    @GetMapping("/organizer-dashboard")
    public String showOrganizerDashboard(@RequestParam(required = false) Integer salesFor, HttpSession session, Model model) {
        User user = organizer(session);
        if (user == null) return "redirect:/dashboard";

        List<Event> myEvents = eventRepository.findByOrganizerId(user.getUserId());
        Map<Integer, Integer> salesMap = new HashMap<>();
        Map<Integer, Long> checkedInMap = new HashMap<>();
        Map<Integer, Double> revenueMap = new HashMap<>();
        double totalRevenue = 0.0;

        for (Event event : myEvents) {
            List<Ticket> eventTickets = ticketRepository.findByEventId(event.getEventId());
            double eventRevenue = eventTickets.stream().mapToDouble(t -> ticketService.facePrice(t, event)).sum();
            salesMap.put(event.getEventId(), eventTickets.size());
            checkedInMap.put(event.getEventId(),
                    eventTickets.stream().filter(t -> "Checked-In".equals(t.getCheckInStatus())).count());
            revenueMap.put(event.getEventId(), eventRevenue);
            totalRevenue += eventRevenue;
        }

        model.addAttribute("myEvents", myEvents);
        model.addAttribute("salesMap", salesMap);
        model.addAttribute("checkedInMap", checkedInMap);
        model.addAttribute("revenueMap", revenueMap);
        model.addAttribute("totalRevenue", totalRevenue);
        // Sales history: the latest payments for one of this organizer's events, or for all of them
        Event salesEvent = myEvents.stream().filter(e -> e.getEventId().equals(salesFor)).findFirst().orElse(null);
        List<Payment> sales = paymentRepository.findTop100ByEventIdInOrderByCreatedAtDesc(
                salesEvent != null ? List.of(salesEvent.getEventId()) : myEvents.stream().map(Event::getEventId).toList());
        Map<Integer, String> buyerNames = new HashMap<>();
        userRepository.findAllById(sales.stream().map(Payment::getUserId).distinct().toList())
                .forEach(buyer -> buyerNames.put(buyer.getUserId(), buyer.getName()));

        model.addAttribute("salesEvent", salesEvent);
        model.addAttribute("sales", sales);
        model.addAttribute("buyerNames", buyerNames);
        model.addAttribute("chartLabels", myEvents.stream().map(Event::getTitle).toList());
        model.addAttribute("chartRevenue", myEvents.stream().map(e -> revenueMap.get(e.getEventId())).toList());
        return "organizer-dashboard";
    }

    @PostMapping("/check-in")
    public String processCheckIn(@RequestParam String qrCode, HttpSession session, RedirectAttributes redirectAttributes) {
        User user = organizer(session);
        if (user == null) return "redirect:/dashboard";

        String code = qrCode.trim();
        try {
            ticketService.checkIn(user.getUserId(), code);
            redirectAttributes.addFlashAttribute("successMsg", "Success! Ticket " + code + " is valid. Attendee checked in.");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/organizer-dashboard";
    }

    private static User organizer(HttpSession session) {
        User user = (User) session.getAttribute("loggedInUser");
        return user != null && "Organizer".equals(user.getRole()) ? user : null;
    }

    private static String backToForm(Model model, String action, String error) {
        model.addAttribute("formAction", action);
        model.addAttribute("errorMessage", error);
        return "create-event";
    }

    // Returns the problem to show, or null when the form is valid
    private static String validate(Event event, BindingResult binding) {
        if (binding.hasErrors()) return "Check the date and number fields.";
        if (blank(event.getTitle()) || blank(event.getDescription()) || blank(event.getVenue())
                || blank(event.getCategory()) || blank(event.getImageUrl())) return "Fill in every field.";
        if (event.getEventDate() == null || event.getEventDate().isBefore(LocalDate.now())) return "The date cannot be in the past.";
        if (event.getRegularPrice() == null || !(event.getRegularPrice() >= 0)) return "Regular price cannot be negative.";
        if (event.getRegularCapacity() == null || event.getRegularCapacity() < 1) return "Regular capacity must be at least 1.";
        if (event.getVipCapacity() != null && event.getVipCapacity() < 0) return "VIP capacity cannot be negative.";
        if (event.getVipCapacity() != null && event.getVipCapacity() > 0
                && (event.getVipPrice() == null || !(event.getVipPrice() >= 0))) return "Enter a valid VIP price.";
        return null;
    }

    private static boolean blank(String value) { return value == null || value.isBlank(); }
}
