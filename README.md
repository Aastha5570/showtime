# 🎬 Showtime — High-Concurrency & Backend Systems (EVENT BOOKING ENGINE)

Showtime is my first trial case project using SprintBoot & Docker that handed successfully after learning these technologies from past 3 months 
-Dedication -Practice -Innovation & -Believe is all you need 

**Discover events. Choose your seats. Book your experience.**

A test* case of BookMyShow like website clone using java
Showtime is a full-stack event discovery and ticket-booking application built with **Java, Spring Boot, Spring Data JPA, and modern web technologies**. It allows users to explore events, discover nearby cinemas, select seats, make secure online payments, and manage their bookings through a unified platform.

The application features a responsive interface, real-time seat availability within the local application, secure authentication, and Razorpay payment integration.

---

## Key Features

- **Event Discovery:** Search and filter events by category, city, and cinema.
- **Nearby Cinemas:** Discover nearby cinemas using geolocation.
- **Seat Booking:** Interactive seat selection and temporary reservations.
- **Authentication:** Secure signup, login, and session management.
- **Payments:** Razorpay integration with secure payment verification.
- **Booking Management:** Booking history and printable tickets.

---

##  Technology Stack

| Layer | Technologies |
|---|---|
| Backend | Java, Spring Boot |
| Data Access | Spring Data JPA, Hibernate |
| Frontend | HTML, CSS, JavaScript |
| Database | H2 Database, MySQL |
| Authentication | Spring Security, BCrypt, HTTP Sessions |
| Payments | Razorpay Checkout API |
| Build Tool | Maven |
| Testing | JUnit, Spring Boot Test |
| Containerization | Docker, Docker Compose (optional) |

---

## Application Architecture

```text
                    SHOWTIME
                       |
          +------------+------------+
          |                         |
     Frontend                  Spring Boot
   HTML / CSS / JS                 |
          |                +-------+-------+
          |                |               |
          |           REST APIs       Spring Security
          |                |               |
          |           Service Layer   Authentication
          |                |
          |          Spring Data JPA
          |                |
          |          +-----+-----+
          |          |           |
          |         H2         MySQL
          |
          +-------- Razorpay Checkout
                         |
                   Payment Gateway
```

### Booking and Payment Flow

1. User selects an event and available seats.
2. Application creates a temporary seat reservation.
3. Backend generates a Razorpay payment order.
4. User completes payment through Razorpay Checkout.
5. Backend verifies the payment signature.
6. Payment is verified and captured.
7. Booking is confirmed only after successful payment processing.
8. User can access the confirmed ticket from booking history.

---

##  Getting Started

### Prerequisites

- JDK 25 or newer
- Git
- Internet connection for dependency downloads
- Razorpay account (optional, for payment testing)

**Note:** Maven Wrapper is included. Installing Maven separately is not required.

### 1. Clone the Repository

```bash
git clone <YOUR_REPOSITORY_URL>
```

### 2. Navigate to the Project

```powershell
cd project-java
```

### 3. Start the Application

```powershell
.\mvnw.cmd spring-boot:run
```

### 4. Open the Application

Visit:

http://localhost:8080

The application uses an embedded H2 database by default. Sample event listings are seeded on the first startup, and local data persists across restarts.

## Deploy the Full App on Vercel

Vercel's Container Runtime (currently in beta) can run the Spring Boot server and its bundled frontend together. This repository includes a root `Dockerfile` for that deployment; the app serves the frontend and `/api` endpoints from the same origin.

1. Import this repository into Vercel and set the project root to the repository root.
2. Select the **Container** framework preset if Vercel does not detect it automatically.
3. Add these environment variables to the Vercel project. Use a MySQL database endpoint reachable from Vercel:

   - `MYSQL_URL` — JDBC URL, for example `jdbc:mysql://<host>:3306/<database>?sslMode=REQUIRED`
   - `MYSQL_USER` — database username
   - `MYSQL_PASSWORD` — database password
   - `RAZORPAY_KEY_ID` and `RAZORPAY_KEY_SECRET` — optional until payments are enabled
   - `RAZORPAY_WEBHOOK_SECRET` — optional webhook verification secret

4. Enable Vercel's Container Runtime beta / Fluid Compute if prompted, then deploy. The container listens on port `80` and starts with the `vercel` Spring profile.

The Vercel profile requires MySQL credentials at startup. The database user needs permission to create tables on first startup; the app schema and shared login sessions are stored in MySQL. Do not use the local H2 file database for this deployment: Vercel containers can scale down or run multiple instances, and their local files are not persistent or shared. The database is a separate data service; the web app and API remain in this single Vercel deployment.

---

## 💳 Razorpay Integration

Showtime supports Razorpay Checkout for online ticket payments.

### Step 1: Generate API Keys

1. Sign in to the [Razorpay Dashboard](https://dashboard.razorpay.com/).
2. Switch to **Test Mode**.
3. Navigate to Account & Settings → API Keys.
4. Generate test API keys.

### Step 2: Configure Environment Variables

Set the credentials in PowerShell:

```powershell
$env:RAZORPAY_KEY_ID = "rzp_test_your_key_id"
$env:RAZORPAY_KEY_SECRET = "your_test_key_secret"
```

### Step 3: Start the Application

```powershell
.\mvnw.cmd spring-boot:run
```

The public Key ID is used by the browser, while the secret remains exclusively on the server.

### Payment Security

- Server-side Razorpay order creation.
- HMAC-based payment signature verification.
- Server-side payment verification and capture.
- Webhook signature verification.
- Refund handling for payments received after seat reservations expire.

**Important:** Never expose your Razorpay Key Secret in frontend JavaScript or commit credentials to GitHub.

For production deployment, configure HTTPS, live credentials through a secret manager, and a publicly accessible webhook endpoint:

```text
/api/payments/razorpay/webhook
```

Subscribe to:

- `payment.captured`
- `payment.failed`

Configure `RAZORPAY_WEBHOOK_SECRET` separately.

---

##  Database Configuration

### Default: H2 Database

No additional database installation is required.

The application automatically uses an embedded H2 database for local development.

### Optional: MySQL with Docker

Start Docker Desktop and execute:

```powershell
docker compose up -d
```

Configure the database:

```powershell
$env:MYSQL_URL = "jdbc:mysql://localhost:3307/project_java?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"

$env:MYSQL_USER = "project_user"
$env:MYSQL_PASSWORD = "local_password"
```

Start the application:

```powershell
.\mvnw.cmd spring-boot:run
```

MySQL is published on port `3307` by default to avoid conflicts with an existing MySQL installation.

**Note:** Default credentials are intended for local development only.

---

## 📡 REST API Documentation

All APIs are available under the `/api` prefix.

### Authentication APIs

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/auth/signup` | Register a new account |
| POST | `/api/auth/login` | Authenticate user |
| GET | `/api/auth/me` | Get current account |
| POST | `/api/auth/logout` | End user session |

### Event & Cinema APIs

| Method | Endpoint | Description |
|---|---|---|
| GET | `/api/events` | Retrieve all events |
| GET | `/api/events/{id}` | Retrieve event details |
| GET | `/api/cinemas?city=Mumbai` | Retrieve cinemas by city |

### Booking APIs

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/bookings` | Reserve selected seats |
| POST | `/api/bookings/{id}/payment-order` | Create or reuse payment order |
| POST | `/api/bookings/{id}/payment-confirmation` | Verify payment and confirm booking |
| GET | `/api/bookings/mine` | Retrieve account booking history |

### Payment APIs

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/payments/razorpay/webhook` | Process Razorpay payment webhooks |

### Additional API

| Method | Endpoint | Description |
|---|---|---|
| Existing API | `/api/notes` | Notes API |

**Booking Request Example**

```json
{
  "eventId": 1,
  "customerName": "Aastha Gupta",
  "customerEmail": "aasthagupta5570@example.com",
  "seats": ["J1", "J2"]
}
```

Seat reservations are held for five minutes.

For payment-related booking requests, the reservation authorization must also be supplied using the `X-Booking-Token` header unless the authenticated account matches the booking email.

---

##  Security & Reliability

Showtime incorporates multiple security and consistency measures:

- BCrypt password hashing.
- Server-side session authentication.
- Secure handling of Razorpay credentials.
- HMAC verification of payment responses.
- Transactional seat reservation and payment confirmation.
- Database write locking on event records.
- Unique event/seat constraints to prevent duplicate bookings.
- Temporary seat holds with automatic expiration.
- Refund requests when captured payments cannot be matched to valid reservations.

---

##  Running Tests

Execute the following command:

```powershell
.\mvnw.cmd test
```

The test suite uses an in-memory H2 database and does not require MySQL or Docker.

---

##  Project Highlights

| Feature | Implementation |
|---|---|
| Event Discovery | Search and filtering |
| Cinema Discovery | Browser geolocation |
| Seat Management | Temporary seat reservations |
| Authentication | BCrypt and server sessions |
| Payment Processing | Razorpay integration |
| Database | H2 / MySQL |
| Booking Security | Transactions and unique constraints |
| Ticket Management | Booking history and printable tickets |

---

## ⚠️ Current Limitations

- Cinema schedules and event listings are seeded sample data.
- Cinema inventory is not connected to a live cinema-distribution partner.
- Live cinema availability requires an authorized distribution feed.
- Nearby cinema discovery depends on browser geolocation permissions.
- Razorpay payments require valid API credentials.

---

##  Future Enhancements

- Live cinema and event inventory integration.
- Email booking confirmations and ticket delivery.
- QR-code-based ticket verification.
- Admin dashboard for event and cinema management.
- Advanced event recommendations.
- Analytics dashboard for booking trends.
- Cloud deployment and production monitoring.

---

##  Developer

**Showtime — Event Discovery & Seat Booking Platform**

Built using Java, Spring Boot, Spring Data JPA, and Razorpay.

---

##  License

This project is developed for educational and demonstration purposes. Add an appropriate open-source license before distributing it publicly.

---

**Showtime — Your Next Experience Starts Here.** 🎬
