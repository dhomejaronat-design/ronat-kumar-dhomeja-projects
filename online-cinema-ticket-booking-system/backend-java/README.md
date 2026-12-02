# Cinema Booking API (Java, Spring Boot)

A Java version of the cinema booking back end, built with Spring Boot, Spring Data JPA (Hibernate) and MySQL, and tested with JUnit 5.

It focuses on the hard part of ticketing: **two people must never get the same seat**, even when they click at the same moment.

## How booking works

1. **Hold.** `POST /api/tickets/hold` reserves a seat for 10 minutes while the customer pays.
2. **Confirm.** `POST /api/tickets/{id}/confirm` turns the hold into a booked ticket. Confirming twice is safe and returns the same ticket.
3. **Expire.** A hold that is not confirmed in time is released, and the seat becomes free for the next customer.

## How double booking is prevented

| Problem | Solution |
|---|---|
| Two customers click the same seat at once | A database unique constraint on `(showtime, row, col)`. The first insert wins and the second gets `409 Conflict`. |
| A customer confirms or cancels a ticket twice at once | Optimistic locking (`@Version`) on the ticket |
| A customer never pays | Holds expire after 10 minutes and are cleaned up before the next hold on that showtime |
| Someone guesses another customer's ticket ID | Tickets are only found together with the owner's email; anyone else gets `404` |
| Rounding errors in prices | Prices are stored in whole cents |
| Someone picks seat 9 in a 5-seat row | Seats are checked against the hall's size (`400 Bad Request`) |

## API

| Method | Path | What it does |
|---|---|---|
| GET | `/api/films` | List films |
| POST/PUT/DELETE | `/api/films`, `/api/films/{id}` | Manage films |
| GET/POST | `/api/halls` | List or add cinema halls (rows x columns) |
| GET | `/api/showtimes?filmId=1` | Showtimes for a film |
| POST | `/api/showtimes` | Add a showtime |
| GET | `/api/showtimes/{id}/seats` | Seat map: rows of `AVAILABLE`, `HELD`, `BOOKED` |
| POST | `/api/tickets/hold` | Hold a seat |
| POST | `/api/tickets/{id}/confirm?email=` | Confirm a hold |
| DELETE | `/api/tickets/{id}?email=` | Cancel before the showtime starts |
| GET | `/api/tickets?email=` | A customer's tickets |

Errors come back as standard problem details (RFC 7807) with `400`, `404`, `409` or `410 Gone` for an expired hold.

## Tests

27 JUnit 5 tests run against an in-memory H2 database:

- **Booking rules:** holds, confirms, expiry, cancelling, seat map, prices in cents
- **Concurrency:** 20 threads race for the same seat and exactly one wins; 5 threads booking different seats all succeed
- **HTTP layer:** status codes and JSON through MockMvc
- **Entity rules:** seat bounds and hold expiry, as plain unit tests

A test clock is injected so the tests can move time forward to check expiry, without waiting.

```bash
mvn test
```

## Run it

Needs Java 21 and Maven.

```bash
# Quick start with an in-memory database, no MySQL needed
mvn spring-boot:run -Dspring-boot.run.profiles=dev

# With MySQL
export DB_URL=jdbc:mysql://localhost:3306/cinemaverse_java
export DB_USER=root
export DB_PASSWORD=your_password
mvn spring-boot:run
```

The API runs on http://localhost:8080.

## Layout

```
src/main/java/com/cinemaverse/
  model/        Film, CinemaHall, Showtime, Ticket (JPA entities)
  repository/   Spring Data JPA repositories
  service/      BookingService (holds, confirms, expiry) and CatalogService
  web/          REST controllers, request/response records, error handling
src/test/java/com/cinemaverse/   JUnit 5 tests
```
