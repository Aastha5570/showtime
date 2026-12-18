# Showtime — Event Booking Engine

A Spring Boot event-discovery and seat-booking application using Java, Spring
Data JPA, and MySQL. The home page includes event search, category and city
filters, seat selection, account signup/login, and booking confirmation.

## Requirements

- JDK 25 or newer

The Maven wrapper is included, so a separate Maven installation is not needed.
By default the app stores local data in an embedded H2 database, so Docker is
not required to run the demo.

## Run locally

```powershell
cd C:\Users\anshu\Documents\java\project-java
.\mvnw.cmd spring-boot:run
```

Open `http://localhost:8080` for the website. Event listings are seeded on the
first start and local database data persists across app restarts.

To use MySQL instead, start Docker Desktop and run:

```powershell
docker compose up -d
$env:MYSQL_URL = "jdbc:mysql://localhost:3307/project_java?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
$env:MYSQL_USER = "project_user"
$env:MYSQL_PASSWORD = "local_password"
.\mvnw.cmd spring-boot:run
```

The API listens on the same origin. Create an account and log in; the login
response sets a session cookie. Send that cookie when checking the current
account or logging out:

```powershell
curl.exe -i -c cookies.txt -X POST http://localhost:8080/api/auth/signup -H "Content-Type: application/json" -d '{"email":"person@example.com","password":"correct-horse"}'
curl.exe -i -c cookies.txt -b cookies.txt -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" -d '{"email":"person@example.com","password":"correct-horse"}'
curl.exe -b cookies.txt http://localhost:8080/api/auth/me
curl.exe -b cookies.txt -X POST http://localhost:8080/api/auth/logout
```

The booking API is:

- `GET /api/events` — list events and current seat availability
- `GET /api/events/{id}` — event details and booked seat labels
- `POST /api/bookings` — hold 1–8 seats for five minutes using `eventId`,
  `customerName`, `customerEmail`, and a `seats` array (for example
  `["A1","A2"]`)
- `POST /api/bookings/{id}/mock-payment` — simulate success or failure with
  `{"simulateSuccess":true}`; retry is allowed until the seat hold expires
- `GET /api/bookings/mine` — view tickets and booking status for the signed-in
  account's email

Seat holds and payment confirmation are written transactionally while holding
a database write lock on the event row. A unique event/seat constraint provides
a second safeguard against double-booking when requests compete. The checkout
is a mock gateway: it never takes card details or charges money.

Passwords are stored as BCrypt hashes. Signup requires a valid email address
and a password between 8 and 72 characters; login uses a server-side session.
The notes API remains available at `/api/notes`.

MySQL connection values can be overridden with `MYSQL_URL`, `MYSQL_USER`, and
`MYSQL_PASSWORD`. Docker Compose publishes MySQL on port `3307` by default so
it can run alongside a local MySQL server using `3306`; override this with
`MYSQL_PORT` if needed. The default credentials are for local development only.
If you use an existing MySQL server, create the `project_java` database and
configure those environment variables before starting the application.

## Run tests

```powershell
.\mvnw.cmd test
```

Tests use an in-memory H2 database and do not require MySQL to be running.
