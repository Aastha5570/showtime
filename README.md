# Project Java

A Spring Boot REST API using Java, Spring Data JPA, and MySQL.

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

The API listens on `http://localhost:8080`. Create an account and log in; the
login response sets a session cookie. Send that cookie when checking the
current account or logging out:

```powershell
curl.exe -i -c cookies.txt -X POST http://localhost:8080/api/auth/signup -H "Content-Type: application/json" -d '{"email":"person@example.com","password":"correct-horse"}'
curl.exe -i -c cookies.txt -b cookies.txt -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" -d '{"email":"person@example.com","password":"correct-horse"}'
curl.exe -b cookies.txt http://localhost:8080/api/auth/me
curl.exe -b cookies.txt -X POST http://localhost:8080/api/auth/logout
```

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
