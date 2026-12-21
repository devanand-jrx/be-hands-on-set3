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

## API

Times are local office time (Asia/Kolkata), sent and returned as `yyyy-MM-ddTHH:mm`.

| Method | Path | What |
|---|---|---|
| GET | `/api/rooms` | Seeded rooms |
| POST | `/api/bookings` | Create a booking (201, 400, 404, 409, 422) |
| GET | `/api/bookings/{id}` | One booking |
| POST | `/api/bookings/{id}/cancel` | Cancel; a second cancel returns the same result |
| GET | `/api/rooms/{roomId}/bookings?date=2027-01-05` | A room's active bookings on a date, in time order |
| GET | `/api/free-slots?date=2027-01-05&durationMinutes=30&attendees=a@x.com,b@x.com` | Slots in 09:00–18:00 when all attendees are free, each with the rooms free and big enough |

`POST /api/bookings` accepts an optional `Idempotency-Key` header (1–100 chars). A retry with the same key
and body returns the original booking with `Idempotent-Replayed: true`; the same key with a different body is 422.

```bash
curl -X POST localhost:8080/api/bookings -H 'Content-Type: application/json' -d '{"roomId":3,"title":"Planning","organiserEmail":"asha@example.com","attendeeEmails":["ravi@example.com"],"startTime":"2027-01-05T10:00","endTime":"2027-01-05T11:00"}'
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
| 1 | Room Booking API | [#1](../../pull/1) |
| 2 | Free Slots & Safe Booking | [#2](../../pull/2) |
