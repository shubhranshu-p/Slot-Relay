package com.slotrelay.dto;

import jakarta.validation.constraints.*;
import java.time.Instant;

public final class Requests {
    private Requests() {}

    public record CreateSlot(
            @NotBlank @Size(max = 100) String resourceName,
            @NotNull @Future Instant startsAt) {}

    public record Reserve(
            @NotBlank @Email @Size(max = 254) String email) {}
}
