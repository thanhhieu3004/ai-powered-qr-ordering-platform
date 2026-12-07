package com.booking.booking.web.mapper;

import com.booking.booking.domain.RestaurantTable;
import com.booking.booking.web.dto.TableDtos;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface TableMapper {

    TableDtos.AvailableTable toAvailable(RestaurantTable table);

    TableDtos.TableResponse toResponse(RestaurantTable table);
}
