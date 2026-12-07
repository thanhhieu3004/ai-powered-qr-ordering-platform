package com.booking.booking.repository;

import com.booking.booking.domain.CustomerOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, UUID> {

    List<CustomerOrder> findByBookingId(UUID bookingId);

    @org.springframework.data.jpa.repository.Query(
            "select distinct o from CustomerOrder o left join fetch o.items where o.id = :id")
    java.util.Optional<CustomerOrder> findByIdWithItems(@org.springframework.data.repository.query.Param("id") UUID id);
}
