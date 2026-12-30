# VibeCheck: The Ticketing Platform

Event ticketing web app built with Java 26, Spring Boot 4.1, Thymeleaf, Bootstrap 5 and MySQL.
All payments are simulated.

## Setup (Windows)

1. Install JDK 26 and MySQL Server. Keep port 3306 and choose a root password.
2. The app uses `root` / `root` by default. If yours differs, set it in the terminal you will run the app from:
   ```powershell
   $env:DB_USERNAME = "root"; $env:DB_PASSWORD = "your-password"
   ```
3. Run the app, then open http://localhost:8080. The first start creates the `vibecheck_db` database and its tables.
   ```powershell
   .\mvnw.cmd spring-boot:run
   ```

Run the tests (no MySQL needed):

```powershell
.\mvnw.cmd test
```

## Demo accounts

The password for all three is `app.demo.password` in `src/main/resources/application.properties`.

| Email | Role |
|---|---|
| organizer@vibecheck.test | Organizer |
| attendee@vibecheck.test | Attendee |
| buyer@vibecheck.test | Attendee |

## Demo data

A new database starts with 14 events, sample customers and a sales history. Two events have ended
(ZFC 002 and Rise Above All 10X). Eight upcoming ones use names, dates, venues, starting
prices and posters from public listings on tickify.live; their seat counts and sales are made up for this project.
The posters belong to the event organizers and load from Tickify's website, so they need an internet connection.
Without one, a local placeholder is shown.

To start over with fresh data, stop the app, run `DROP DATABASE vibecheck_db;` in MySQL, and start it again.
This deletes everything in that database.

## Demo script (about 5 minutes)

1. On the dashboard, try **This week** and **Free entry**, then point out the ended events in grey at the bottom. Open one: buying is closed.
2. Log in as the attendee, open **Technovation** and buy a Regular ticket with the result set to *declined*. No ticket is issued.
3. Buy it again with *approved*, then open the receipt and the wallet with its QR code and payment history.
4. List the ticket for resale. Try a price above the 110% cap first.
5. Log in as the buyer in a private window and buy it from the Resale Market. The entry code changes.
6. Log in as the organizer. In **Studio**, enter the new code in Gate Scanner, then enter it again to see it rejected.
7. Show the revenue chart. Click **Sales** on an ended event to see its full sales history, then edit an upcoming event.

More detail: [module guide](docs/MODULE_GUIDE.md), [contributions](docs/CONTRIBUTIONS.md), [putting it online](docs/HOSTING.md).
