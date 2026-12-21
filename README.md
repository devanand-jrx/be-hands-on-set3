# be-hands-on-set3

Meeting room booking service: book rooms without overlaps, find common free slots for attendees.

Spring Boot 3.4.0 · Java 21 · H2 (in-memory, PostgreSQL mode) · Flyway · springdoc OpenAPI

## Run

```bash
mvn spring-boot:run          # http://localhost:8080
```

API docs while it runs: Swagger UI at http://localhost:8080/swagger-ui.html, OpenAPI JSON at
http://localhost:8080/v3/api-docs.

## Test

```bash
mvn test
```

## Error format

Every error response has the same JSON shape:

```json
{ "timestamp": "...", "status": 400, "code": "VALIDATION_FAILED", "message": "...", "path": "/...",
  "fieldErrors": [ { "field": "phone", "message": "must be 10 digits" } ] }
```

## Pull requests

| # | Question | PR link |
|---|----------|---------|
| 1 | Room Booking API | |
| 2 | Free Slots & Safe Booking | |
