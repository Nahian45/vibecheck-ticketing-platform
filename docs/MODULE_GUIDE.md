# Module guide

Written so every team member can explain how the app works, including those who did not write code.

**The big picture:** the browser sends a request to a *controller*. The controller asks a *service* to apply the rules.
The service reads and saves data through *repositories*, which talk to MySQL. A *template* then turns the result into a page.

## The four parts

"Presented by" is who explains the part in class.
Who did what is in [contributions](CONTRIBUTIONS.md).

| Part | Main files | Presented by |
|---|---|---|
| 1. Accounts | `AuthController`, `PasswordConfig`, login, register and dashboard pages | Umme Salma Jui |
| 2. Events and organizer studio | `EventController`, event, create-event and studio pages | Sharif Al Nahian |
| 3. Buying and payment | `PaymentController`, checkout and receipt pages | Ziyadul Islam |
| 4. Wallet, QR codes and resale | `TicketController`, `QrCodeService`, wallet and resale pages | Meher Nigar Tandra |

Shared by all four: the database tables, `TicketService` (the ticket rules), demo data, tests and hosting.

## 1. Accounts (`AuthController`)
- Handles registering, logging in and logging out. Each user is an Attendee or an Organizer.
- Passwords are stored as BCrypt hashes, so nobody can read them from the database.
- After login, the server remembers the user in a session.

**Likely question:** *Why not store the password itself?* If the database leaks, plain passwords leak too. A hash can be checked but not reversed.

## 2. Events and organizer studio (`EventController`)
- Organizers create, edit and delete events, see revenue and each event's sales history, and check tickets in at the gate.
- Capacity can't be set below the number of tickets already sold.
- Deleting an event removes its tickets and marks the holders' payments as refunded.

**Likely question:** *What if the ticket price changes after a sale?* Each ticket stores the price paid (`facePrice`), so past revenue stays correct.

## 3. Buying and payment (`PaymentController`, `TicketService.buy`)
- Buy, then checkout, then pay, then receipt. The payment result is chosen on screen because the payment is simulated.
- A declined payment is recorded, but no ticket is issued and stock doesn't change.

**Likely question:** *What if two people buy the last ticket together?* The event's database row is locked during a purchase.
The second buyer waits, then sees that it is sold out. An automated test covers this.

## 4. Wallet, QR codes and resale (`TicketController`, `QrCodeService`)
- The wallet shows tickets, QR codes and payment history. Only the owner can load a ticket's QR code.
- Resale closes 3 days before the event, and the price is capped at 110% of the original.
- After a resale, the ticket gets a new code, so the seller's old one stops working.

**Likely question:** *Why cap the price?* To discourage ticket scalping.

## Database tables
| Table | Holds |
|---|---|
| `users` | Accounts and roles |
| `events` | Event details, prices and remaining stock |
| `tickets` | Owner, tier, entry code, check-in status and resale listing |
| `payments` | Every simulated payment: Success, Failed or Refunded |

## Known limits
- Payments and refunds are simulated. "Forgot password" is not implemented.
- The gate scanner takes a typed code, or one from a scanner that types like a keyboard. It doesn't use the camera.
- Tables link by ID without foreign keys; the service layer keeps them consistent.
