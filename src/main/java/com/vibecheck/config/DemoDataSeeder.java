package com.vibecheck.config;

import com.vibecheck.entity.Event;
import com.vibecheck.entity.Payment;
import com.vibecheck.entity.Ticket;
import com.vibecheck.entity.User;
import com.vibecheck.repository.EventRepository;
import com.vibecheck.repository.PaymentRepository;
import com.vibecheck.repository.TicketRepository;
import com.vibecheck.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Fills a new database once with demo accounts, events and a made-up sales history.
@Component
@ConditionalOnProperty(name = "app.demo.enabled", havingValue = "true")
public class DemoDataSeeder implements CommandLineRunner {

    private static final String ORGANIZER_EMAIL = "organizer@vibecheck.test";
    private static final String NOTE = "\n\nDemo listing for a university project. Tickets and payments here are simulated.";
    // Linked, not copied: these posters belong to the event organizers
    private static final String POSTERS = "https://tickify.live/media/event-picture/";
    private static final String[] METHODS = {"bKash", "Card", "Nagad"};

    private final UserRepository userRepository;
    private final EventRepository eventRepository;
    private final TicketRepository ticketRepository;
    private final PaymentRepository paymentRepository;
    private final PasswordEncoder passwordEncoder;
    private final String demoPassword;

    private int paymentCount;

    public DemoDataSeeder(UserRepository userRepository, EventRepository eventRepository, TicketRepository ticketRepository,
                          PaymentRepository paymentRepository, PasswordEncoder passwordEncoder,
                          @Value("${app.demo.password}") String demoPassword) {
        this.userRepository = userRepository;
        this.eventRepository = eventRepository;
        this.ticketRepository = ticketRepository;
        this.paymentRepository = paymentRepository;
        this.passwordEncoder = passwordEncoder;
        this.demoPassword = demoPassword;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.findByEmail(ORGANIZER_EMAIL) != null) return;

        String password = passwordEncoder.encode(demoPassword);
        Integer organizer = addUser("Demo Organizer", ORGANIZER_EMAIL, "Organizer", password).getUserId();
        User attendee = addUser("Demo Attendee", "attendee@vibecheck.test", "Attendee", password);
        addUser("Demo Buyer", "buyer@vibecheck.test", "Attendee", password);
        List<User> customers = new ArrayList<>();
        for (String name : new String[]{"Ayan Karim", "Nusrat Haque", "Tanvir Alam", "Mim Sultana", "Farhan Reza", "Sadia Noor"}) {
            customers.add(addUser(name, "customer" + (customers.size() + 1) + "@vibecheck.test", "Attendee", password));
        }

        LocalDate today = LocalDate.now();

        // --- Ended events, on their real past dates ---
        Event boxing = addEvent(organizer, "ZFC 002: Pride of Bangladesh", "Sports", "/images/zfc002.webp", LocalDate.of(2026, 9, 18),
                "Zulcan Indoor Arena, Bangladesh", "Bare-knuckle boxing fight night.", 500, 40, 2000, 10);
        sell(boxing, customers, 40, 10); // Sold out

        // The original events, unless the old backup (which already has them) was imported
        if (!eventRepository.existsByTitle("Rise Above All 10X")) {
            Event rise = addEvent(organizer, "Rise Above All 10X", "Tech", "/images/Aoo.webp", LocalDate.of(2026, 11, 27),
                    "KIB Complex, Khamar Bari Rd, Dhaka 1215", "The 10th edition of the public speaking and career event.", 1100, 45, 5000, 6);
            sell(rise, customers, 32, 4);
            sale(attendee, rise, "Regular", LocalDate.of(2026, 11, 10).atTime(19, 42)).setCheckInStatus("Checked-In");

            Event weeknd = addEvent(organizer, "The Weeknd - After Hours Til Dawn Asia Tour", "Music", "/images/weeknd.webp", today.plusDays(30),
                    "Asia Tour", "Live stadium concert.", 31000, 10, 38000, 5);
            // Bought first-hand by one customer, then resold to another
            Ticket resold = sale(customers.get(1), weeknd, "Regular", at(today.minusDays(12), 11, 5));
            resold.setUserId(customers.get(2).getUserId());
            pay(customers.get(2), weeknd, "Regular", "Resale", 32500, "Success", at(today.minusDays(6), 21, 18), resold.getTicketId());

            // One Regular ticket left, to show an event selling out
            Event esports = addEvent(organizer, "JnU Esports Carnival", "Sports", "/images/Jnu.webp", today.plusDays(14),
                    "Jagannath University", "Campus esports tournament and gaming festival.", 100, 40, 1000, 10);
            sell(esports, customers, 39, 3);

            // Inside the 3-day window, to show that resale is closed
            Event winds = addEvent(organizer, "Winds of Metropolis", "Music", "/images/Wof.webp", today.plusDays(2),
                    "KIB, Dhaka", "An evening of live music.", 799, 50, 3000, 4);
            sell(winds, customers, 21, 2);
        }

        Event technovation = addEvent(organizer, "Technovation", "Tech", "/images/technovation.webp", today.plusDays(45),
                "Josephite IT Club, Dhaka", "Student technology festival with contests and project displays.", 200, 150, 800, 10);
        sell(technovation, customers, 18, 3);
        sale(attendee, technovation, "Regular", at(today.minusDays(3), 20, 15));
        list(sale(customers.get(0), technovation, "Regular", at(today.minusDays(9), 16, 30)), 210);
        list(sale(customers.get(3), technovation, "VIP", at(today.minusDays(8), 13, 12)), 850);
        pay(attendee, technovation, "VIP", "Primary", 800, "Failed", at(today.minusDays(3), 20, 11), null);
        pay(customers.get(4), technovation, "Regular", "Primary", 200, "Failed", at(today.minusDays(2), 9, 50), null);

        // --- Names, dates, venues and starting prices from public listings on tickify.live (30 Dec 2026).
        // Seat counts and sales are made up. ---
        sell(addEvent(organizer, "Electro Music Flashmob 1.0", "Music", POSTERS + "249648683a9f2507dea1bc6d68f85bb8.webp", LocalDate.of(2027, 1, 1),
                "The Grand Pavilion Hall, Rajshahi", "Electronic music night in Rajshahi.", 400, 80, 0, 0), customers, 26, 0);
        sell(addEvent(organizer, "Rooh-e-Sukoon", "Music", POSTERS + "d7e6564c7a0e13b4959de144d8ae339f.webp", LocalDate.of(2027, 1, 8),
                "Golden Tulip The Grandmark, Banani", "Live music evening in Banani.", 1100, 60, 0, 0), customers, 17, 0);
        sell(addEvent(organizer, "Inception Games Esports Tournament Week", "Sports", POSTERS + "9b29ef6b6973800aa1f60fabb362abbc.webp", LocalDate.of(2027, 1, 10),
                "Online qualifier, LAN final in Dhaka", "Esports week with online qualifiers and a LAN final.", 249, 100, 0, 0), customers, 34, 0);
        sell(addEvent(organizer, "Dohai Ma Bonbibi", "Theater", POSTERS + "93145b9d8d39ec3a6126a31560612236.webp", LocalDate.of(2027, 1, 15),
                "Jatra Biroti, House 63, Banani", "Stage performance at Jatra Biroti.", 750, 50, 0, 0), customers, 12, 0);
        sell(addEvent(organizer, "University of Scholars Half Marathon", "Sports", POSTERS + "76899121508164a94734df24ea30cf4a.webp", LocalDate.of(2027, 1, 23),
                "Hatirjheel Amphitheater, Dhaka", "Early-morning half marathon around Hatirjheel.", 1099, 120, 0, 0), customers, 22, 0);
        sell(addEvent(organizer, "18th National Science Festival", "Tech", POSTERS + "6840b2533caa425197bddd0053d726ee.webp", LocalDate.of(2027, 2, 4),
                "St. Gregory's High School & College, Dhaka", "Three-day school science festival, 4 to 6 February.", 50, 200, 0, 0), customers, 9, 0);

        // Free entry, with no tickets taken yet
        addEvent(organizer, "Hult Prize at IUBAT", "Tech", POSTERS + "d26a8e3edbc6f9ff4d198b9f254f11e9.webp", LocalDate.of(2027, 1, 25),
                "IUBAT Campus", "Campus round of the Hult Prize student startup competition.", 0, 150, 0, 0);
        addEvent(organizer, "Hult Prize at Army IBA Sylhet", "Tech", POSTERS + "a940fc15ca3d41df49dbd2023d5e7010.webp", LocalDate.of(2027, 2, 11),
                "Army Institute of Business Administration, Sylhet", "Campus round of the Hult Prize student startup competition.", 0, 100, 0, 0);
    }

    // Spreads sales over the weeks before the event (or before today), and checks most people in once it has ended
    private void sell(Event event, List<User> customers, int regular, int vip) {
        LocalDate lastDay = event.isPast() ? event.getEventDate() : LocalDate.now();
        for (int i = 0; i < regular + vip; i++) {
            int n = i + event.getEventId() * 11; // So events do not all repeat the same buyers and times
            LocalDateTime soldAt = at(lastDay.minusDays(1 + (n * 5) % 24), 10 + (n * 7) % 12, (n * 17) % 60);
            Ticket ticket = sale(customers.get((n * 5 + i / 6) % customers.size()), event, i < regular ? "Regular" : "VIP", soldAt);
            if (event.isPast() && i % 8 != 0) ticket.setCheckInStatus("Checked-In");
        }
    }

    private Ticket sale(User buyer, Event event, String tier, LocalDateTime soldAt) {
        if (tier.equals("VIP")) event.setVipAvailable(event.getVipAvailable() - 1);
        else event.setRegularAvailable(event.getRegularAvailable() - 1);

        Ticket ticket = new Ticket();
        ticket.setEventId(event.getEventId());
        ticket.setUserId(buyer.getUserId());
        ticket.setTierName(tier);
        ticket.setQrCode("QR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        ticket.setCheckInStatus("Pending");
        ticket.setFacePrice(event.priceFor(tier));
        ticketRepository.save(ticket);
        pay(buyer, event, tier, "Primary", ticket.getFacePrice(), "Success", soldAt, ticket.getTicketId());
        return ticket;
    }

    private void pay(User buyer, Event event, String tier, String type, double amount, String status, LocalDateTime when, Integer ticketId) {
        Payment payment = new Payment();
        payment.setReference(String.format("PAY-DEMO%05d", ++paymentCount));
        payment.setUserId(buyer.getUserId());
        payment.setEventId(event.getEventId());
        payment.setTicketId(ticketId);
        payment.setEventTitle(event.getTitle());
        payment.setTierName(tier);
        payment.setType(type);
        payment.setMethod(METHODS[paymentCount % METHODS.length]);
        payment.setAmount(amount);
        payment.setStatus(status);
        payment.setCreatedAt(when);
        paymentRepository.save(payment);
    }

    private static void list(Ticket ticket, double price) {
        ticket.setIsForResale(true);
        ticket.setResalePrice(price);
    }

    private static LocalDateTime at(LocalDate date, int hour, int minute) { return date.atTime(hour, minute); }

    private User addUser(String name, String email, String role, String passwordHash) {
        User user = new User();
        user.setName(name);
        user.setEmail(email);
        user.setPassword(passwordHash);
        user.setRole(role);
        return userRepository.save(user);
    }

    private Event addEvent(Integer organizerId, String title, String category, String image, LocalDate date, String venue,
                           String description, double regularPrice, int regularCapacity, double vipPrice, int vipCapacity) {
        Event event = new Event();
        event.setOrganizerId(organizerId);
        event.setTitle(title);
        event.setDescription(description + NOTE);
        event.setEventDate(date);
        event.setVenue(venue);
        event.setCategory(category);
        event.setImageUrl(image);
        event.setRegularPrice(regularPrice);
        event.setRegularCapacity(regularCapacity);
        event.setRegularAvailable(regularCapacity);
        event.setVipPrice(vipPrice);
        event.setVipCapacity(vipCapacity);
        event.setVipAvailable(vipCapacity);
        return eventRepository.save(event);
    }
}
