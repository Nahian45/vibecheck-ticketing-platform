package com.vibecheck;

import com.vibecheck.config.DemoDataSeeder;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class VibecheckFlowTests {

    @Autowired WebApplicationContext context;
    @Autowired UserRepository users;
    @Autowired EventRepository events;
    @Autowired TicketRepository tickets;
    @Autowired PaymentRepository payments;
    @Autowired TicketService service;
    @Autowired DemoDataSeeder seeder;

    MockMvc mvc;
    User organizer, seller, buyer;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        organizer = user("Organizer");
        seller = user("Attendee");
        buyer = user("Attendee");
    }

    @Test
    void buyingThroughCheckoutIssuesATicketAndEveryPageRenders() throws Exception {
        Event event = event(10, 5);
        mvc.perform(post("/buy-ticket").session(as(seller)).param("eventId", id(event)).param("tierName", "Regular"))
                .andExpect(redirectedUrl("/checkout?eventId=" + event.getEventId() + "&tierName=Regular"));
        mvc.perform(get("/checkout").session(as(seller)).param("eventId", id(event)).param("tierName", "Regular"))
                .andExpect(status().isOk()).andExpect(view().name("checkout"));
        String receipt = mvc.perform(post("/pay").session(as(seller)).param("eventId", id(event)).param("tierName", "Regular")
                        .param("method", "bKash").param("price", "100.0").param("outcome", "approve"))
                .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();

        Ticket ticket = tickets.findByUserId(seller.getUserId()).get(0);
        assertEquals(4, events.findById(event.getEventId()).orElseThrow().getRegularAvailable());
        mvc.perform(get(receipt).session(as(seller))).andExpect(status().isOk()).andExpect(view().name("receipt"));
        mvc.perform(get("/my-tickets").session(as(seller))).andExpect(status().isOk());
        mvc.perform(get("/ticket-qr/" + ticket.getTicketId()).session(as(seller)))
                .andExpect(status().isOk()).andExpect(content().contentTypeCompatibleWith("image/svg+xml"));
        mvc.perform(get("/ticket-qr/" + ticket.getTicketId()).session(as(buyer))).andExpect(status().isNotFound());
        mvc.perform(get("/event/" + event.getEventId()).session(as(seller))).andExpect(status().isOk());
        for (String page : new String[]{"/login", "/register", "/dashboard", "/resale-market"}) {
            mvc.perform(get(page)).andExpect(status().isOk());
        }
        for (String page : new String[]{"/dashboard", "/organizer-dashboard", "/create-event", "/edit-event/" + event.getEventId()}) {
            mvc.perform(get(page).session(as(organizer))).andExpect(status().isOk());
        }
    }

    @Test
    void quickFiltersCountAndShowTheRightEvents() throws Exception {
        String category = "Cat" + UUID.randomUUID(); // Keeps other tests' events out of the lists
        Event today = filtered(category, 0, 100), week = filtered(category, 6, 100), later = filtered(category, 7, 0), ended = filtered(category, -1, 0);
        Object[][] expected = {{"all", List.of(today, week, later, ended)}, {"today", List.of(today)},
                {"week", List.of(today, week)}, {"free", List.of(later)}, {"unknown", List.of(today, week, later, ended)}};
        for (Object[] row : expected) {
            var result = mvc.perform(get("/dashboard").param("category", category).param("show", (String) row[0]))
                    .andExpect(status().isOk()).andReturn();
            var model = result.getModelAndView().getModel();
            var bubbles = java.util.regex.Pattern.compile("class=\"count\">(\\d+)<").matcher(result.getResponse().getContentAsString())
                    .results().map(m -> m.group(1)).toList();
            List<String> inDatabase = java.util.stream.Stream.of("all", "today", "week", "free")
                    .map(f -> String.valueOf(events.findAll().stream().filter(e -> e.matches(f)).count())).toList();
            assertEquals(inDatabase, bubbles, "numbers shown for All, Today, This week, Free entry");
            List<Integer> shown = ((List<?>) model.get("events")).stream().map(e -> ((Event) e).getEventId()).sorted().toList();
            assertEquals(((List<?>) row[1]).stream().map(e -> ((Event) e).getEventId()).sorted().toList(), shown, "filter " + row[0]);
        }
        mvc.perform(get("/dashboard").param("category", "None" + UUID.randomUUID())).andExpect(status().isOk())
                .andExpect(content().string(containsString("No events match this filter.")));
    }

    @Test
    void freeTicketNeedsNoPaymentMethodButPaidTicketsStillDo() throws Exception {
        Event free = filtered("Tech", 10, 0);
        mvc.perform(get("/checkout").session(as(seller)).param("eventId", id(free)).param("tierName", "Regular"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Get free ticket")))
                .andExpect(content().string(not(containsString("Payment method"))));
        String receipt = mvc.perform(post("/pay").session(as(seller)).param("eventId", id(free)).param("tierName", "Regular")
                        .param("method", "Free").param("price", "0.0").param("outcome", "approve"))
                .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        mvc.perform(get(receipt).session(as(seller))).andExpect(status().isOk()).andExpect(content().string(containsString("Free ticket")));
        assertEquals(1, tickets.findByUserId(seller.getUserId()).size());

        Event paid = event(10, 5);
        assertThrows(BusinessException.class, () -> service.buy(seller.getUserId(), paid.getEventId(), "Regular", "Free", 100, true));
        assertThrows(BusinessException.class, () -> service.buy(seller.getUserId(), paid.getEventId(), "Regular", "Free", 0, true));
    }

    @Test
    void declinedPaymentIssuesNoTicket() {
        Event event = event(10, 5);
        Payment payment = service.buy(seller.getUserId(), event.getEventId(), "Regular", "Card", 100, false);
        assertEquals("Failed", payment.getStatus());
        assertTrue(tickets.findByUserId(seller.getUserId()).isEmpty());
        assertEquals(5, events.findById(event.getEventId()).orElseThrow().getRegularAvailable());
    }

    @Test
    void simultaneousBuyersCannotOversellTheLastTicket() throws Exception {
        Event event = event(10, 1);
        AtomicInteger sold = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(6)) {
            for (int i = 0; i < 6; i++) {
                pool.submit(() -> {
                    start.await();
                    service.buy(seller.getUserId(), event.getEventId(), "Regular", "Card", 100, true);
                    return sold.incrementAndGet();
                });
            }
            start.countDown();
        }
        assertEquals(1, sold.get());
        assertEquals(1, tickets.findByEventId(event.getEventId()).size());
    }

    @Test
    void resaleIsCappedAndReplacesTheQrCode() throws Exception {
        Event event = event(10, 5);
        Ticket ticket = buy(seller, event);
        Integer ticketId = ticket.getTicketId();
        assertThrows(BusinessException.class, () -> service.listForResale(seller.getUserId(), ticketId, 111));
        service.listForResale(seller.getUserId(), ticketId, 110);
        mvc.perform(get("/resale-market").session(as(buyer))).andExpect(status().isOk());
        mvc.perform(get("/my-tickets").session(as(seller))).andExpect(status().isOk());
        assertThrows(BusinessException.class, () -> service.buyResale(seller.getUserId(), ticketId, "Card", 110, true));

        service.buyResale(buyer.getUserId(), ticketId, "Card", 110, true);
        Ticket sold = tickets.findById(ticketId).orElseThrow();
        assertEquals(buyer.getUserId(), sold.getUserId());
        assertNotEquals(ticket.getQrCode(), sold.getQrCode());
        assertFalse(sold.getIsForResale());
    }

    @Test
    void dateRulesAreEnforced() {
        Event past = event(-1, 5);
        assertThrows(BusinessException.class, () -> service.buy(seller.getUserId(), past.getEventId(), "Regular", "Card", 100, true));
        Event soon = event(2, 5);
        Ticket ticket = buy(seller, soon);
        assertThrows(BusinessException.class, () -> service.listForResale(seller.getUserId(), ticket.getTicketId(), 50));
    }

    @Test
    void checkedInTicketLeavesTheResaleMarket() {
        Event event = event(10, 5);
        Ticket ticket = buy(seller, event);
        service.listForResale(seller.getUserId(), ticket.getTicketId(), 100);
        service.checkIn(organizer.getUserId(), ticket.getQrCode());
        assertFalse(tickets.findById(ticket.getTicketId()).orElseThrow().getIsForResale());
        assertThrows(BusinessException.class, () -> service.checkIn(organizer.getUserId(), ticket.getQrCode()));
        assertThrows(BusinessException.class, () -> service.buyResale(buyer.getUserId(), ticket.getTicketId(), "Card", 100, true));
    }

    @Test
    void deletingAnEventRemovesTicketsAndRefundsTheHolder() throws Exception {
        Event event = event(10, 5);
        Ticket ticket = buy(seller, event);
        service.deleteEvent(organizer.getUserId(), event.getEventId());
        assertFalse(tickets.existsById(ticket.getTicketId()));
        assertEquals("Refunded", payments.findByUserIdOrderByPaymentIdDesc(seller.getUserId()).get(0).getStatus());
        mvc.perform(get("/my-tickets").session(as(seller))).andExpect(status().isOk());
    }

    @Test
    void postedIdsCannotOverwriteOtherAccountsOrEvents() throws Exception {
        String email = UUID.randomUUID() + "@vibecheck.test";
        mvc.perform(post("/register").param("userId", seller.getUserId().toString()).param("name", "New").param("email", email)
                .param("password", "secret1").param("role", "Organizer")).andExpect(redirectedUrl("/dashboard"));
        assertEquals(seller.getEmail(), users.findById(seller.getUserId()).orElseThrow().getEmail());
        User attacker = users.findByEmail(email);
        assertTrue(attacker.getPassword().startsWith("$2"));
        mvc.perform(post("/register").param("name", "Again").param("email", email).param("password", "secret1"))
                .andExpect(status().isOk()).andExpect(view().name("register"));

        Event victim = event(10, 5);
        mvc.perform(post("/create-event").session(as(attacker)).param("eventId", id(victim)).param("title", "Mine")
                        .param("description", "d").param("eventDate", LocalDate.now().plusDays(9).toString()).param("venue", "v")
                        .param("category", "Tech").param("imageUrl", "/images/Aoo.webp").param("regularPrice", "10")
                        .param("regularCapacity", "5").param("vipPrice", "0").param("vipCapacity", "0"))
                .andExpect(redirectedUrl("/dashboard"));
        assertEquals("Test event", events.findById(victim.getEventId()).orElseThrow().getTitle());
        assertEquals(1, events.findByOrganizerId(attacker.getUserId()).size());
    }

    @Test
    void editingKeepsSoldTicketsAndPastRevenue() throws Exception {
        Event event = event(10, 5);
        Ticket ticket = buy(seller, event);
        mvc.perform(post("/edit-event/" + event.getEventId()).session(as(organizer)).param("title", "Edited")
                        .param("description", "d").param("eventDate", LocalDate.now().plusDays(9).toString()).param("venue", "v")
                        .param("category", "Tech").param("imageUrl", "/images/Aoo.webp").param("regularPrice", "250")
                        .param("regularCapacity", "8").param("vipPrice", "0").param("vipCapacity", "0"))
                .andExpect(redirectedUrl("/organizer-dashboard"));
        Event edited = events.findById(event.getEventId()).orElseThrow();
        assertEquals("Edited", edited.getTitle());
        assertEquals(7, edited.getRegularAvailable());
        assertEquals(100.0, service.facePrice(tickets.findById(ticket.getTicketId()).orElseThrow(), edited));
    }

    @Test
    void oldPlainTextPasswordIsHashedOnFirstLogin() throws Exception {
        seller.setPassword("old12");
        users.save(seller);
        mvc.perform(post("/login").param("email", seller.getEmail()).param("password", "wrong"))
                .andExpect(view().name("login"));
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/login").param("email", seller.getEmail()).param("password", "old12"))
                    .andExpect(redirectedUrl("/dashboard"));
        }
        assertTrue(users.findById(seller.getUserId()).orElseThrow().getPassword().startsWith("$2"));
    }

    @Test
    void demoDataHasEndedEventsAndAConsistentSalesHistory() throws Exception {
        User demoOrganizer = users.findByEmail("organizer@vibecheck.test");
        List<Event> demoEvents = events.findByOrganizerId(demoOrganizer.getUserId());
        assertEquals(14, demoEvents.size());
        assertTrue(demoEvents.stream().filter(Event::isPast).count() >= 2);
        for (Event event : demoEvents) {
            int seatsTaken = event.getRegularCapacity() - event.getRegularAvailable() + event.getVipCapacity() - event.getVipAvailable();
            List<Ticket> sold = tickets.findByEventId(event.getEventId());
            assertEquals(seatsTaken, sold.size(), event.getTitle());
            assertTrue(event.getRegularAvailable() >= 0 && event.getVipAvailable() >= 0, event.getTitle());
            double paid = payments.findAll().stream()
                    .filter(p -> p.getEventId().equals(event.getEventId()) && p.getType().equals("Primary") && p.getStatus().equals("Success"))
                    .mapToDouble(Payment::getAmount).sum();
            assertEquals(sold.stream().mapToDouble(Ticket::getFacePrice).sum(), paid, 0.01, event.getTitle());
        }
        assertTrue(payments.findAll().stream().noneMatch(p -> p.getCreatedAt().isAfter(LocalDateTime.now())));

        long before = payments.count();
        seeder.run(); // A second start must not add anything
        assertEquals(before, payments.count());
        mvc.perform(get("/organizer-dashboard").session(as(demoOrganizer))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Sales History")));
        Event ended = demoEvents.stream().filter(Event::isPast).findFirst().orElseThrow();
        mvc.perform(get("/organizer-dashboard").param("salesFor", id(ended)).session(as(demoOrganizer))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Sales History: " + ended.getTitle())));
        // Another organizer cannot read these sales by guessing the id
        mvc.perform(get("/organizer-dashboard").param("salesFor", id(ended)).session(as(organizer))).andExpect(status().isOk())
                .andExpect(content().string(not(containsString(ended.getTitle()))));
    }

    private Ticket buy(User user, Event event) {
        Payment payment = service.buy(user.getUserId(), event.getEventId(), "Regular", "bKash", 100, true);
        return tickets.findById(payment.getTicketId()).orElseThrow();
    }

    private User user(String role) {
        User user = new User();
        user.setName("Test " + role);
        user.setEmail(UUID.randomUUID() + "@vibecheck.test");
        user.setPassword("unused");
        user.setRole(role);
        return users.save(user);
    }

    private Event event(int daysAhead, int capacity) {
        Event event = new Event();
        event.setOrganizerId(organizer.getUserId());
        event.setTitle("Test event");
        event.setDescription("Description");
        event.setEventDate(LocalDate.now().plusDays(daysAhead));
        event.setVenue("Venue");
        event.setCategory("Tech");
        event.setImageUrl("/images/Aoo.webp");
        event.setRegularPrice(100.0);
        event.setRegularCapacity(capacity);
        event.setRegularAvailable(capacity);
        event.setVipPrice(0.0);
        event.setVipCapacity(0);
        event.setVipAvailable(0);
        return events.save(event);
    }

    private static String id(Event event) { return event.getEventId().toString(); }

    private static MockHttpSession as(User user) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("loggedInUser", user);
        return session;
    }

    private Event filtered(String category, int daysAway, double price) {
        Event event = event(daysAway, 5);
        event.setCategory(category);
        event.setRegularPrice(price);
        return events.save(event);
    }
}
