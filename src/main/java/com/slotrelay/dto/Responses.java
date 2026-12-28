package com.slotrelay.dto;

import com.slotrelay.entity.Reservation;
import com.slotrelay.entity.ReservationStatus;
import com.slotrelay.entity.Slot;
import java.time.Instant;

public final class Responses {
    private Responses() {}

    public record SlotView(Long id, String resourceName, Instant startsAt,
                           Instant endsAt, boolean available) {
        public static SlotView from(Slot slot, boolean available) {
            return new SlotView(slot.getId(), slot.getResourceName(),
                    slot.getStartsAt(), slot.getStartsAt().plusSeconds(1800), available);
        }
    }

    public record ReservationView(Long id, Long slotId, String email,
                                  ReservationStatus status, Instant createdAt) {
        public static ReservationView from(Reservation reservation) {
            return new ReservationView(reservation.getId(), reservation.getSlot().getId(),
                    reservation.getEmail(), reservation.getStatus(), reservation.getCreatedAt());
        }
    }

    public record Cancellation(Long cancelledId, Long promotedId) {}
}
