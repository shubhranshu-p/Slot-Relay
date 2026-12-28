# Slot-Relay

A Spring Boot REST API for booking appointment slots and managing a first-in, first-out (FIFO) waitlist. It prevents two users from receiving a confirmed booking for the same slot, even when requests arrive concurrently.

## Features

- Create fixed 30-minute appointment slots and list upcoming availability.
- Book a free slot or automatically join its waitlist.
- Cancel a reservation and promote the oldest waiting customer.
- Reject duplicate slots and duplicate active reservations.
- Validate inputs and return meaningful HTTP error codes.
- Run with H2 locally; switch to MySQL for persistent storage.

## Tech stack

Java 17 · Spring Boot 3 · Spring Web · Spring Data JPA · Hibernate · MySQL / H2 · Maven · JUnit 5

## Run locally

Requires a JDK 17 or newer and Maven 3.6.3 or newer.

```bash
mvn spring-boot:run
```

The API starts at `http://localhost:8080`. No database setup is needed for the default H2 profile, but data is lost when the application stops.

Run the automated tests:

```bash
mvn test
```

### MySQL (optional)

Install and start MySQL, then use a MySQL client to run:

```sql
CREATE DATABASE slotrelay;
CREATE USER 'slotrelay'@'localhost' IDENTIFIED BY 'choose-a-local-password';
GRANT ALL PRIVILEGES ON slotrelay.* TO 'slotrelay'@'localhost';
```

Use your local database password rather than committing it to Git:

```bash
export DB_USERNAME=slotrelay
export DB_PASSWORD='choose-a-local-password'
mvn spring-boot:run -Dspring-boot.run.profiles=mysql
```

The application creates or updates the tables automatically for the demo. The MySQL profile uses persistent storage; set `DB_URL` to override the default localhost connection.

## API endpoints

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/slots` | Create a slot |
| GET | `/api/slots` | List future slots, including availability |
| GET | `/api/slots?availableOnly=true` | List only available future slots |
| POST | `/api/slots/{slotId}/reservations` | Book or join waitlist |
| GET | `/api/slots/{slotId}/reservations/{reservationId}` | Check reservation status |
| DELETE | `/api/slots/{slotId}/reservations/{reservationId}` | Cancel and optionally promote |

Responses: `200 OK` for reads/cancellation, `201 Created` for creation, `400 Bad Request` for invalid input, `404 Not Found` for unknown IDs, and `409 Conflict` for duplicate/invalid state.

## Example booking flow

Use an ISO-8601 timestamp in the future on a UTC half-hour boundary (the example uses January 2030). Resource names are normalized to lowercase and trimmed, and slots for the same resource cannot share a start time.

**1. Create a slot**

```bash
curl -X POST http://localhost:8080/api/slots \
  -H 'Content-Type: application/json' \
  -d '{"resourceName":"consultation-room","startsAt":"2030-01-01T10:00:00Z"}'
```

Example response:
```json
{
  "id": 1,
  "resourceName": "consultation-room",
  "startsAt": "2030-01-01T10:00:00Z",
  "endsAt": "2030-01-01T10:30:00Z",
  "available": true
}
```

**2. Book and join the waitlist**

```bash
curl -X POST http://localhost:8080/api/slots/1/reservations \
  -H 'Content-Type: application/json' \
  -d '{"email":"alice@example.com"}'

curl -X POST http://localhost:8080/api/slots/1/reservations \
  -H 'Content-Type: application/json' \
  -d '{"email":"bob@example.com"}'
```

Alice receives `CONFIRMED`; Bob receives `WAITLISTED`. Save the returned reservation IDs. The examples below assume IDs 1 and 2 on a fresh database.

**3. Cancel Alice's reservation**

```bash
curl -X DELETE http://localhost:8080/api/slots/1/reservations/1
```

```json
{"cancelledId":1,"promotedId":2}
```

**4. Check Bob's status**

```bash
curl http://localhost:8080/api/slots/1/reservations/2
```

Bob's reservation is now `CONFIRMED`. If nobody is waiting, cancelling a confirmed reservation makes the slot available again.

## Architecture

```
HTTP request
     |
BookingController    (REST endpoints and validation)
     |
BookingService       (booking rules and transactions)
     |
JPA Repositories     (queries and pessimistic locking)
     |
H2 / MySQL           (relational storage)
```

Two tables:

- **slots** — id, resource_name, starts_at. A unique constraint prevents identical slots for the same resource.
- **reservations** — id, slot_id (foreign key), email, status, created_at. A composite index on slot_id, status and id supports waitlist lookup.

One slot has many reservations, but all booking and cancellation operations enforce at most one confirmed reservation per slot.

### Preventing double booking

A naive check-then-insert can fail: two simultaneous requests might both read that a slot is free. Slot-Relay obtains a pessimistic write lock on the slot row inside a transaction before checking booking state. A second request for the same slot waits for the first to commit. It then sees the confirmed reservation and joins the waitlist. The service uses READ_COMMITTED isolation for writes, and both reserve and cancel acquire the same lock first.

The invariant is enforced by the service transaction, not by a unique constraint on confirmed reservations. Other write paths must follow the same locking protocol. The oldest waiting reservation is selected by ascending generated ID (arrival order as serialized by the slot lock). Promotion and cancellation are committed atomically.

### DSA and SQL

- The waitlist models a FIFO queue without keeping transient state in application memory.
- A database index supports searching reservations by slot and status and retrieving the oldest waiting ID.
- Listing slots builds a Java HashSet of occupied slot IDs for average O(1) membership checks, then filters the list.

Example SQL to inspect queue state in MySQL:

```sql
SELECT s.resource_name, r.email, r.status, r.created_at
FROM reservations r JOIN slots s ON s.id = r.slot_id
WHERE s.id = 1
ORDER BY r.id;
```

## Tests

The JUnit integration tests cover concurrent requests, FIFO promotion, cancelled waitlist entries, duplicate reservations, validation, duplicate slot creation and missing slots. They use H2 and the real Spring transaction/repository layer, plus MockMvc for HTTP validation.

## Limitations

This is a small backend learning project, not a production scheduling service. There is no authentication, authorization, payment, expiry timer, notification system, pagination or frontend. Anyone who knows the IDs can access or cancel a reservation, so do not expose this demo or store real customer data. Availability is informational and can change immediately; the booking transaction is authoritative. MySQL is optional; the included integration tests run on H2. A production version would use migrations, authentication and authorization, and test concurrency against MySQL itself.
