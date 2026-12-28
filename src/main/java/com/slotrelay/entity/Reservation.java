package com.slotrelay.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "reservations", indexes = {
        @Index(name = "idx_slot_status_id", columnList = "slot_id,status,id")
})
public class Reservation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "slot_id", nullable = false)
    private Slot slot;

    @Column(nullable = false, length = 254)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private ReservationStatus status;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected Reservation() {}

    public Reservation(Slot slot, String email, ReservationStatus status) {
        this.slot = slot;
        this.email = email;
        this.status = status;
        this.createdAt = Instant.now();
    }

    public void cancel() { status = ReservationStatus.CANCELLED; }
    public void confirm() { status = ReservationStatus.CONFIRMED; }
    public Long getId() { return id; }
    public Slot getSlot() { return slot; }
    public String getEmail() { return email; }
    public ReservationStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
