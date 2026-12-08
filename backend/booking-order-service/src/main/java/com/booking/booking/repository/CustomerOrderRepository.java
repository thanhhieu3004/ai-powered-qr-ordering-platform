package com.booking.booking.repository;

import com.booking.booking.domain.CustomerOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, UUID> {

    @Query("select distinct o from CustomerOrder o left join fetch o.items where o.id = :id")
    Optional<CustomerOrder> findByIdWithItems(@Param("id") UUID id);

    @Query("select distinct o from CustomerOrder o left join fetch o.items "
            + "where o.tableId = :tableId order by o.createdAt desc")
    List<CustomerOrder> findByTableIdWithItems(@Param("tableId") Long tableId);
}
