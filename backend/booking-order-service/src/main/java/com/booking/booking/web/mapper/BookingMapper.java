package com.booking.booking.web.mapper;

import com.booking.booking.domain.Booking;
import com.booking.booking.web.dto.BookingDtos;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface BookingMapper {

    BookingDtos.BookingResponse toResponse(Booking booking);
}
