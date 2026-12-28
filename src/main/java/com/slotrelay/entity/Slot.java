package com.slotrelay.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "slots", uniqueConstraints = @UniqueConstraint(
        name = "uk_resource_start", columnNames = {"resource_name", "starts_at"}))
public class Slot {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "resource_name", nullable = false, length = 100)
    private String resourceName;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    protected Slot() {}

    public Slot(String resourceName, Instant startsAt) {
        this.resourceName = resourceName;
        this.startsAt = startsAt;
    }

    public Long getId() { return id; }
    public String getResourceName() { return resourceName; }
    public Instant getStartsAt() { return startsAt; }
}
