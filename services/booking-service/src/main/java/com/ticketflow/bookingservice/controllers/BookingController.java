package com.ticketflow.bookingservice.controllers;

import com.ticketflow.bookingservice.dto.AvailabilityResponse;
import com.ticketflow.bookingservice.dto.BookingRequest;
import com.ticketflow.bookingservice.dto.BookingResponse;
import com.ticketflow.bookingservice.dto.PayRequest;
import com.ticketflow.bookingservice.security.Caller;
import com.ticketflow.bookingservice.service.BookingService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService service;

    public BookingController(BookingService service) {
        this.service = service;
    }

    @PostMapping
    ResponseEntity<BookingResponse> create(@Valid @RequestBody BookingRequest request, Authentication auth) {
        BookingResponse created = BookingResponse.from(
                service.book(request.eventId(), request.customerId(), request.quantity(), Caller.of(auth)));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    /** The caller's bookings (an ADMIN sees all, with an optional {@code ?customerId=} filter). Newest first. */
    @GetMapping
    List<BookingResponse> list(@RequestParam(required = false) Long customerId, Authentication auth) {
        return service.list(customerId, Caller.of(auth)).stream().map(BookingResponse::from).toList();
    }

    /** Seats taken (PENDING + CONFIRMED) and remaining for an event. */
    @GetMapping("/events/{eventId}/availability")
    AvailabilityResponse availability(@PathVariable Long eventId) {
        return service.availability(eventId);
    }

    @GetMapping("/{id}")
    BookingResponse get(@PathVariable Long id, Authentication auth) {
        return BookingResponse.from(service.getOwned(id, Caller.of(auth)));
    }

    @PostMapping("/{id}/cancel")
    BookingResponse cancel(@PathVariable Long id, Authentication auth) {
        return BookingResponse.from(service.cancel(id, Caller.of(auth)));
    }

    /** Pays a PENDING booking: CONFIRMED on success, CANCELLED (seats released) if the payment fails. */
    @PostMapping("/{id}/pay")
    BookingResponse pay(@PathVariable Long id, @Valid @RequestBody(required = false) PayRequest request,
                        Authentication auth) {
        return BookingResponse.from(service.pay(id, request == null ? null : request.cardToken(), Caller.of(auth)));
    }
}
