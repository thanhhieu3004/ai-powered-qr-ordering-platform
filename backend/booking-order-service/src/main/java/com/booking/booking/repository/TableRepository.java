package com.booking.booking.repository;

import com.booking.booking.domain.RestaurantTable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TableRepository extends JpaRepository<RestaurantTable, Long> {

    /** Bàn còn hoạt động (chưa xoá mềm), sắp xếp theo số bàn. */
    List<RestaurantTable> findAllByDeletedAtIsNullOrderByNumberAsc();

    /** Toàn bộ bàn kể cả đã xoá mềm (dùng cho admin). */
    List<RestaurantTable> findAllByOrderByNumberAsc();

    Optional<RestaurantTable> findByIdAndDeletedAtIsNull(Long id);

    Optional<RestaurantTable> findByQrCodeAndDeletedAtIsNull(UUID qrCode);

    boolean existsByNumberAndDeletedAtIsNull(String number);

    boolean existsByNumberAndDeletedAtIsNullAndIdNot(String number, Long id);
}