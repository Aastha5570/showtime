# Showtime — Event Booking Engine

A Spring Boot event-discovery and seat-booking application using Java, Spring
Data JPA, and MySQL. The home page includes event search, category and city
filters, seat selection, account signup/login, and booking confirmation.

## Requirements

- JDK 25 or newer
- Docker Desktop with Docker Compose, or a local MySQL 8 server

The Maven wrapper is included, so a separate Maven installation is not needed.

## Run locally

Start the MySQL database:

```powershell
docker compose up -d
```

Start the application in another terminal:

```powershell
.\mvnw.cmd spring-boot:run
```

Open `http://localhost:8080` for the website. Event listings are seeded on the
first start. The API listens on the same origin. Create an account and log in;
the login response sets a session cookie. Send that cookie when checking the
current account or logging out:

```powershell
curl.exe -i -c cookies.txt -X POST http://localhost:8080/api/auth/signup -H "Content-Type: application/json" -d '{"email":"person@example.com","password":"correct-horse"}'
curl.exe -i -c cookies.txt -b cookies.txt -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" -d '{"email":"person@example.com","password":"correct-horse"}'
curl.exe -b cookies.txt http://localhost:8080/api/auth/me
curl.exe -b cookies.txt -X POST http://localhost:8080/api/auth/logout
```

The booking API is:

- `GET /api/events` — list events and current seat availability
- `GET /api/events/{id}` — event details and booked seat labels
- `POST /api/bookings` — book 1–8 seats using `eventId`, `customerName`,
  `customerEmail`, and a `seats` array (for example `["A1","A2"]`)

Bookings are written transactionally while holding a database write lock on
the event row. A unique event/seat constraint provides a second safeguard
against double-booking when requests compete. Booking currently confirms a
reservation directly; payment processing is not integrated.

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
