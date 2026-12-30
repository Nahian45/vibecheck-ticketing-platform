# VibeCheck: The Ticketing Platform

VibeCheck is an event ticketing website. People can browse events, buy tickets, get a QR code for entry, and resell
tickets they can't use. Organizers can create events, follow their sales, and check tickets in at the gate.

Built with Java, Spring Boot, Thymeleaf, Bootstrap and MySQL. All payments are simulated, so no real money is used.

## Test accounts

| Role | Email | Password |
|---|---|---|
| Organizer | organizer@vibecheck.test | demo1234 |
| Attendee | attendee@vibecheck.test | demo1234 |
| Second attendee | buyer@vibecheck.test | demo1234 |

You can also create a new account to test with. Click **Sign up** on the login page and choose Attendee or Organizer.

## Test data

The site starts with 14 sample events, sample customers and a sales history.

| What to test | Use this | Expected result |
|---|---|---|
| Buy a ticket | Technovation, "Payment approved" | Receipt, then a QR code in My Tickets |
| Failed payment | Technovation, "Payment declined" | No ticket is issued |
| Free ticket | Hult Prize at IUBAT | No payment method is asked for |
| Ended event | Rise Above All 10X | Buying is closed |
| Resale price limit | List a ticket above 110% of its price | The price is refused |
| Resale | List a ticket, then buy it as the second attendee | The ticket moves to the buyer with a new code |
| Gate check-in | Log in as organizer and enter a ticket code twice | Accepted once, then rejected |
| Sales history | Organizer Studio, "Sales" on an event | A list of that event's sales |

Event names and posters for some samples come from public listings on tickify.live and belong to their organizers.
