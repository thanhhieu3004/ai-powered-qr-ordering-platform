package com.booking.booking.repository;

import com.booking.booking.domain.BookingStatus;
import com.booking.booking.domain.RestaurantTable;
import com.booking.booking.domain.TableStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface TableRepository extends JpaRepository<RestaurantTable, Long> {

    /**
     * Tìm bàn còn trống cho khoảng thời gian + số khách:
     * <ul>
     *   <li>đủ sức chứa</li>
     *   <li>trạng thái có thể nhận đặt (EMPTY/RESERVED)</li>
     *   <li>không có booking trùng thời gian đang hiệu lực</li>
     * </ul>
     */
    @Query("""
            select t from RestaurantTable t
            where t.capacity >= :partySize
              and t.status in :tableStatuses
              and not exists (
                  select 1 from Booking b
                  where b.tableId = t.id
                    and b.status in :bookingStatuses
                    and b.startTime < :endTime
                    and b.endTime > :startTime
              )
            order by t.capacity asc, t.id asc
            """)
    List<RestaurantTable> findAvailable(@Param("partySize") int partySize,
                                        @Param("startTime") Instant startTime,
                                        @Param("endTime") Instant endTime,
                                        @Param("tableStatuses") Collection<TableStatus> tableStatuses,
                                        @Param("bookingStatuses") Collection<BookingStatus> bookingStatuses);
}
