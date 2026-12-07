package com.booking.payment.repository;

import com.booking.payment.domain.KitchenOrder;
import com.booking.payment.domain.KitchenOrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface KitchenOrderRepository extends JpaRepository<KitchenOrder, UUID> {

    List<KitchenOrder> findByKitchenIdAndStatusInOrderByCreatedAtAsc(String kitchenId, List<KitchenOrderStatus> statuses);

    Optional<KitchenOrder> findByOrderId(UUID orderId);
}
