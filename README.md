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

The API listens on `http://localhost:8080`. Try the notes endpoints:

```powershell
curl.exe http://localhost:8080/api/notes
curl.exe -X POST http://localhost:8080/api/notes -H "Content-Type: application/json" -d '{"title":"My first note"}'
```

MySQL connection values can be overridden with `MYSQL_URL`, `MYSQL_USER`, and
`MYSQL_PASSWORD`. The defaults are for local development only. If you use an
existing MySQL server, create the `project_java` database and configure those
environment variables before starting the application.

## Run tests

```powershell
.\mvnw.cmd test
```

Tests use an in-memory H2 database and do not require MySQL to be running.
