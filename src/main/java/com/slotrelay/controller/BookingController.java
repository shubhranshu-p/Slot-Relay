package com.slotrelay.controller;

import com.slotrelay.dto.Requests.*;
import com.slotrelay.dto.Responses.*;
import com.slotrelay.service.BookingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/slots")
public class BookingController {
    private final BookingService service;

    public BookingController(BookingService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SlotView create(@Valid @RequestBody CreateSlot request) {
        return service.create(request);
    }

    @GetMapping
    public List<SlotView> list(@RequestParam(defaultValue = "false") boolean availableOnly) {
        return service.list(availableOnly);
    }

    @PostMapping("/{slotId}/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationView reserve(@PathVariable Long slotId, @Valid @RequestBody Reserve request) {
        return service.reserve(slotId, request);
    }

    @GetMapping("/{slotId}/reservations/{reservationId}")
    public ReservationView get(@PathVariable Long slotId, @PathVariable Long reservationId) {
        return service.getReservation(slotId, reservationId);
    }

    @DeleteMapping("/{slotId}/reservations/{reservationId}")
    public Cancellation cancel(@PathVariable Long slotId, @PathVariable Long reservationId) {
        return service.cancel(slotId, reservationId);
    }
}
