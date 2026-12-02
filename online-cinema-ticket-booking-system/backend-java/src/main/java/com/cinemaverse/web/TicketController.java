package com.cinemaverse.web;

import com.cinemaverse.service.BookingService;
import com.cinemaverse.web.Dtos.HoldRequest;
import com.cinemaverse.web.Dtos.TicketResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private final BookingService booking;

    public TicketController(BookingService booking) {
        this.booking = booking;
    }

    @PostMapping("/hold")
    @ResponseStatus(HttpStatus.CREATED)
    public TicketResponse hold(@Valid @RequestBody HoldRequest request) {
        return TicketResponse.from(booking.holdSeat(
                request.showtimeId(), request.row(), request.col(), request.email()));
    }

    @PostMapping("/{id}/confirm")
    public TicketResponse confirm(@PathVariable Long id, @RequestParam String email) {
        return TicketResponse.from(booking.confirm(id, email));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable Long id, @RequestParam String email) {
        booking.cancel(id, email);
    }

    @GetMapping
    public List<TicketResponse> mine(@RequestParam String email) {
        return booking.ticketsFor(email).stream().map(TicketResponse::from).toList();
    }
}
