package com.slotrelay;

import com.slotrelay.dto.Requests.*;
import com.slotrelay.dto.Responses.*;
import com.slotrelay.entity.ReservationStatus;
import com.slotrelay.exception.ApiException;
import com.slotrelay.service.BookingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.IntStream;

import static com.slotrelay.entity.ReservationStatus.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
class BookingServiceTest {
    @Autowired BookingService service;

    private Instant futureStart() {
        return Instant.ofEpochSecond((Instant.now().getEpochSecond() / 1800 + 48) * 1800);
    }

    private SlotView newSlot() {
        return service.create(new CreateSlot(UUID.randomUUID().toString(), futureStart()));
    }

    @Test
    void cancellationPromotesWaitlistInArrivalOrder() {
        Long slot = newSlot().id();
        var a = service.reserve(slot, new Reserve("a@example.com"));
        var b = service.reserve(slot, new Reserve("b@example.com"));
        var c = service.reserve(slot, new Reserve("c@example.com"));

        assertThat(a.status()).isEqualTo(CONFIRMED);
        assertThat(b.status()).isEqualTo(WAITLISTED);
        assertThat(c.status()).isEqualTo(WAITLISTED);
        assertThat(service.cancel(slot, a.id()).promotedId()).isEqualTo(b.id());
        assertThat(service.getReservation(slot, a.id()).status()).isEqualTo(CANCELLED);
        assertThat(service.getReservation(slot, b.id()).status()).isEqualTo(CONFIRMED);
        assertThat(service.cancel(slot, b.id()).promotedId()).isEqualTo(c.id());
        assertThat(service.getReservation(slot, c.id()).status()).isEqualTo(CONFIRMED);
        service.cancel(slot, c.id());
        assertThat(service.list(true)).extracting(SlotView::id).contains(slot);
    }

    @Test
    void cancellingWaitlistedCustomerDoesNotPromoteAnyone() {
        Long slot = newSlot().id();
        var a = service.reserve(slot, new Reserve("a@example.com"));
        var b = service.reserve(slot, new Reserve("b@example.com"));
        var c = service.reserve(slot, new Reserve("c@example.com"));
        assertThat(service.cancel(slot, b.id()).promotedId()).isNull();
        assertThat(service.cancel(slot, b.id()).promotedId()).isNull();
        assertThat(service.getReservation(slot, a.id()).status()).isEqualTo(CONFIRMED);
        assertThat(service.cancel(slot, a.id()).promotedId()).isEqualTo(c.id());
    }

    @Test
    void duplicateActiveReservationIsRejectedButCancelledUserCanRejoin() {
        Long slot = newSlot().id();
        var a = service.reserve(slot, new Reserve("a@example.com"));
        assertThatThrownBy(() -> service.reserve(slot, new Reserve("A@example.com")))
                .isInstanceOf(ApiException.class).hasMessageContaining("active reservation");
        service.cancel(slot, a.id());
        assertThat(service.reserve(slot, new Reserve("a@example.com")).status()).isEqualTo(CONFIRMED);
    }

    @Test
    void eightSimultaneousRequestsHaveExactlyOneConfirmedBooking() throws Exception {
        Long slot = newSlot().id();
        int users = 8;
        ExecutorService executor = Executors.newFixedThreadPool(users);
        CountDownLatch ready = new CountDownLatch(users);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<ReservationView>> futures = IntStream.range(0, users)
                    .mapToObj(i -> executor.submit(() -> {
                        ready.countDown();
                        if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Timed out");
                        return service.reserve(slot, new Reserve("user" + i + "@example.com"));
                    })).toList();
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            List<ReservationStatus> statuses = new ArrayList<>();
            for (var future : futures) {
                var result = future.get(20, TimeUnit.SECONDS);
                statuses.add(service.getReservation(slot, result.id()).status());
            }
            assertThat(statuses.stream().filter(s -> s == CONFIRMED).count()).isEqualTo(1);
            assertThat(statuses.stream().filter(s -> s == WAITLISTED).count()).isEqualTo(7);
            assertThat(service.list(true)).extracting(SlotView::id).doesNotContain(slot);
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }
}
