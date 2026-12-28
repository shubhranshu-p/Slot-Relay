package com.slotrelay.service;

import com.slotrelay.dto.Requests.*;
import com.slotrelay.dto.Responses.*;
import com.slotrelay.entity.*;
import com.slotrelay.exception.ApiException;
import com.slotrelay.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.Instant;
import java.util.*;

import static com.slotrelay.entity.ReservationStatus.*;

@Service
public class BookingService {
    private final SlotRepository slots;
    private final ReservationRepository reservations;

    public BookingService(SlotRepository slots, ReservationRepository reservations) {
        this.slots = slots;
        this.reservations = reservations;
    }

    @Transactional
    public SlotView create(CreateSlot request) {
        Instant start = request.startsAt();
        if (!start.isAfter(Instant.now()) || start.getEpochSecond() % 1800 != 0 || start.getNano() != 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Choose a future UTC half-hour boundary");
        }
        Slot slot = slots.saveAndFlush(new Slot(request.resourceName().strip().toLowerCase(Locale.ROOT), start));
        return SlotView.from(slot, true);
    }

    @Transactional(readOnly = true)
    public List<SlotView> list(boolean availableOnly) {
        Set<Long> occupied = new HashSet<>(reservations.findOccupiedSlotIds(CONFIRMED));
        return slots.findByStartsAtAfterOrderByStartsAtAscIdAsc(Instant.now()).stream()
                .filter(slot -> !availableOnly || !occupied.contains(slot.getId()))
                .map(slot -> SlotView.from(slot, !occupied.contains(slot.getId())))
                .toList();
    }

    // Every reservation mutation locks the same parent slot first.
    // READ_COMMITTED ensures reads after acquiring the lock see prior committed bookings.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReservationView reserve(Long slotId, Reserve request) {
        Slot slot = lockSlot(slotId);
        requireFuture(slot);
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        if (reservations.existsBySlotIdAndEmailAndStatusNot(slotId, email, CANCELLED)) {
            throw new ApiException(HttpStatus.CONFLICT, "You already have an active reservation for this slot");
        }
        ReservationStatus status = reservations.existsBySlotIdAndStatus(slotId, CONFIRMED)
                ? WAITLISTED : CONFIRMED;
        return ReservationView.from(reservations.save(new Reservation(slot, email, status)));
    }

    @Transactional(readOnly = true)
    public ReservationView getReservation(Long slotId, Long reservationId) {
        return ReservationView.from(findReservation(slotId, reservationId));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Cancellation cancel(Long slotId, Long reservationId) {
        Slot slot = lockSlot(slotId);
        Reservation reservation = findReservation(slotId, reservationId);
        if (reservation.getStatus() == CANCELLED) {
            return new Cancellation(reservationId, null);
        }
        requireFuture(slot);
        boolean wasConfirmed = reservation.getStatus() == CONFIRMED;
        reservation.cancel();

        Long promotedId = null;
        if (wasConfirmed) {
            Optional<Reservation> next = reservations.findFirstBySlotIdAndStatusOrderByIdAsc(slotId, WAITLISTED);
            if (next.isPresent()) {
                next.get().confirm(); // JPA dirty checking saves this update on commit.
                promotedId = next.get().getId();
            }
        }
        return new Cancellation(reservationId, promotedId);
    }

    private Slot lockSlot(Long slotId) {
        return slots.lockById(slotId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Slot not found"));
    }

    private Reservation findReservation(Long slotId, Long reservationId) {
        return reservations.findByIdAndSlotId(reservationId, slotId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Reservation not found"));
    }

    private void requireFuture(Slot slot) {
        if (!slot.getStartsAt().isAfter(Instant.now())) {
            throw new ApiException(HttpStatus.CONFLICT, "The slot has already started");
        }
    }
}
