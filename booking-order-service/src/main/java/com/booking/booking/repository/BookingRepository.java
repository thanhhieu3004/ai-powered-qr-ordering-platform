package com.booking.booking.repository;

import com.booking.booking.domain.Booking;
import com.booking.booking.domain.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface BookingRepository extends JpaRepository<Booking, UUID> {

    Optional<Booking> findByIdempotencyKey(String idempotencyKey);

    @Query("""
            select count(b) > 0 from Booking b
            where b.tableId = :tableId
              and b.status in :statuses
              and b.startTime < :endTime
              and b.endTime > :startTime
            """)
    boolean existsOverlapping(@Param("tableId") Long tableId,
                              @Param("startTime") Instant startTime,
                              @Param("endTime") Instant endTime,
                              @Param("statuses") Collection<BookingStatus> statuses);
}
