package com.booking.menu.repository;

import com.booking.menu.domain.Dish;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface DishRepository extends JpaRepository<Dish, String> {

    List<Dish> findByActiveTrue();

    List<Dish> findByCategoryId(Long categoryId);

    List<Dish> findByIdIn(Collection<String> ids);

    /**
     * Trừ tồn kho an toàn (không âm) bằng điều kiện {@code stock >= qty}.
     *
     * @return số dòng cập nhật (0 nếu không đủ hàng)
     */
    @Modifying
    @Query("update Dish d set d.stock = d.stock - :qty where d.id = :id and d.stock >= :qty")
    int decrementStock(@Param("id") String id, @Param("qty") int qty);

    @Modifying
    @Query("update Dish d set d.promoStock = d.promoStock - :qty where d.id = :id and d.promoStock >= :qty")
    int decrementPromoStock(@Param("id") String id, @Param("qty") int qty);
}
