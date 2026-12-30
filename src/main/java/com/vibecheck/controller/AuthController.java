package com.vibecheck.controller;

import com.vibecheck.entity.User;
import com.vibecheck.entity.Event;
import com.vibecheck.repository.UserRepository;
import com.vibecheck.repository.EventRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
public class AuthController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    // 1. Load the Login Page
    @GetMapping({"/", "/login"})
    public String showLoginPage() {
        return "login";
    }

    // 2. Load the Registration Page
    @GetMapping("/register")
    public String showRegisterPage() {
        return "register";
    }

    // 3. Handle Registration Form Submission, then log the new user in.
    // Fields are read one by one so a posted userId can never overwrite an existing account.
    @PostMapping("/register")
    public String processRegistration(@RequestParam String name, @RequestParam String email, @RequestParam String password,
                                      @RequestParam(defaultValue = "Attendee") String role, Model model, HttpServletRequest request) {
        String cleanEmail = email.trim();
        int passwordBytes = password.getBytes(StandardCharsets.UTF_8).length;
        if (name.isBlank() || cleanEmail.isEmpty()) return registerError(model, "Enter your name and email.");
        // BCrypt only supports up to 72 bytes
        if (password.length() < 6 || passwordBytes > 72) return registerError(model, "Password must be 6 to 72 characters.");
        if (userRepository.findByEmail(cleanEmail) != null) return registerError(model, "That email is already registered.");

        User user = new User();
        user.setName(name.trim());
        user.setEmail(cleanEmail);
        user.setPassword(passwordEncoder.encode(password));
        // Force strict capitalization for Thymeleaf UI matching
        user.setRole(role.equalsIgnoreCase("organizer") ? "Organizer" : "Attendee");
        try {
            startSession(request, userRepository.saveAndFlush(user));
        } catch (DataIntegrityViolationException e) { // Same email registered at the same moment
            return registerError(model, "That email is already registered.");
        }
        return "redirect:/dashboard";
    }

    // 4. Handle Login Form Submission (With Session Tracking)
    @PostMapping("/login")
    public String processLogin(@RequestParam String email, @RequestParam String password, Model model, HttpServletRequest request) {
        User user = userRepository.findByEmail(email.trim());
        if (user != null && passwordMatches(user, password)) {
            startSession(request, user);
            return "redirect:/dashboard";
        }
        model.addAttribute("error", "Invalid email or password");
        return "login";
    }

    // Accounts from the old backup hold plain-text passwords; hash them on first login
    private boolean passwordMatches(User user, String password) {
        if (user.getPassword().startsWith("$2")) return passwordEncoder.matches(password, user.getPassword());
        if (!user.getPassword().equals(password)) return false;
        user.setPassword(passwordEncoder.encode(password));
        userRepository.save(user);
        return true;
    }

    private void startSession(HttpServletRequest request, User user) {
        request.getSession();
        request.changeSessionId(); // Prevents session fixation
        request.getSession().setAttribute("loggedInUser", user);
    }

    private String registerError(Model model, String message) {
        model.addAttribute("error", message);
        return "register";
    }

    // 5. Logout Endpoint
    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate(); // Destroys the session memory
        return "redirect:/login";
    }

    // 6. Load the Dashboard with Dynamic Filtering
    @GetMapping("/dashboard")
    public String showDashboard(@RequestParam(required = false) String category,
                                @RequestParam(required = false) String show, Model model) {
        List<Event> events = eventRepository.findAll();

        // Number on each quick filter
        Map<String, Long> counts = new HashMap<>();
        for (String filter : new String[]{"all", "today", "week", "free"}) {
            counts.put(filter, events.stream().filter(e -> e.matches(filter)).count());
        }
        model.addAttribute("counts", counts);
        model.addAttribute("currentShow", show != null && counts.containsKey(show) ? show : "all");

        // If a category was clicked, filter the database. Otherwise, show all.
        if (category != null && category.isBlank()) category = null;
        if (category != null) events = eventRepository.findByCategory(category);

        // Soonest first, with ended events at the bottom
        events = events.stream().filter(e -> e.matches(show))
                .sorted(Comparator.comparing(Event::isPast).thenComparing(e -> Math.abs(e.getDaysUntil())))
                .toList();
        model.addAttribute("events", events);
        model.addAttribute("currentCategory", category); // Tells the UI which button to highlight

        return "dashboard";
    }
}