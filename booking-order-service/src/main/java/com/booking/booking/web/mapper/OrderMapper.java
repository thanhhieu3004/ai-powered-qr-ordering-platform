package com.booking.booking.web.mapper;

import com.booking.booking.domain.CustomerOrder;
import com.booking.booking.domain.OrderItem;
import com.booking.booking.web.dto.OrderDtos;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface OrderMapper {

    OrderDtos.OrderResponse toResponse(CustomerOrder order);

    OrderDtos.OrderItemResponse toItemResponse(OrderItem item);
}
