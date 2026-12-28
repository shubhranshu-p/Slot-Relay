package com.slotrelay.repository;

import com.slotrelay.entity.Reservation;
import com.slotrelay.entity.ReservationStatus;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {
    boolean existsBySlotIdAndStatus(Long slotId, ReservationStatus status);

    boolean existsBySlotIdAndEmailAndStatusNot(Long slotId, String email, ReservationStatus status);

    Optional<Reservation> findFirstBySlotIdAndStatusOrderByIdAsc(Long slotId, ReservationStatus status);

    Optional<Reservation> findByIdAndSlotId(Long id, Long slotId);

    @Query("select distinct r.slot.id from Reservation r where r.status = :status")
    List<Long> findOccupiedSlotIds(@Param("status") ReservationStatus status);
}
