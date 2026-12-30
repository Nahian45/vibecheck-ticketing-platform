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
