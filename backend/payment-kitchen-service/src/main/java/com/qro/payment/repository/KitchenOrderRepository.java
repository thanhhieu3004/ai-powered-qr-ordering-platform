package com.qro.payment.repository;

import com.qro.payment.domain.KitchenOrder;
import com.qro.payment.domain.KitchenOrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface KitchenOrderRepository extends JpaRepository<KitchenOrder, UUID> {

    List<KitchenOrder> findByKitchenIdAndStatusInOrderByCreatedAtAsc(String kitchenId, List<KitchenOrderStatus> statuses);

    Optional<KitchenOrder> findByOrderId(UUID orderId);
}
