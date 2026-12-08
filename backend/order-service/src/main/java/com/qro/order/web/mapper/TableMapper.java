package com.qro.order.web.mapper;

import com.qro.order.domain.RestaurantTable;
import com.qro.order.web.dto.TableDtos;
import org.springframework.stereotype.Component;

@Component
public class TableMapper {

    public RestaurantTable toEntity(Long restaurantId, TableDtos.CreateTableRequest request) {
        return new RestaurantTable(restaurantId, request.number().trim(), request.capacity());
    }

    public void updateEntity(TableDtos.UpdateTableRequest request, RestaurantTable table) {
        table.setNumber(request.number().trim());
        table.setCapacity(request.capacity());
        table.touch();
    }

    public TableDtos.TableResponse toResponse(RestaurantTable table, String qrCodeUrl) {
        return new TableDtos.TableResponse(
                table.getId(),
                table.getNumber(),
                table.getCapacity(),
                table.getStatus(),
                table.getQrCode(),
                qrCodeUrl,
                table.getQrCodeImageUrl());
    }

    public TableDtos.AdminTableResponse toAdminResponse(RestaurantTable table, String qrCodeUrl) {
        return new TableDtos.AdminTableResponse(
                table.getId(),
                table.getNumber(),
                table.getCapacity(),
                table.getStatus(),
                table.getQrCode(),
                qrCodeUrl,
                table.getQrCodeImageUrl(),
                table.getCreatedAt(),
                table.getUpdatedAt(),
                table.getDeletedAt());
    }
}