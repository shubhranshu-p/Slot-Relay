package com.slotrelay.repository;

import com.slotrelay.entity.Slot;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SlotRepository extends JpaRepository<Slot, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Slot s where s.id = :id")
    Optional<Slot> lockById(@Param("id") Long id);

    List<Slot> findByStartsAtAfterOrderByStartsAtAscIdAsc(Instant now);
}
