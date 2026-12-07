package com.booking.booking.web;

import com.booking.booking.service.TableService;
import com.booking.booking.web.dto.TableDtos;
import com.booking.common.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/tables")
@RequiredArgsConstructor
public class TableController {

    private final TableService tableService;

    /**
     * Tìm bàn trống theo khoảng thời gian + số khách.
     * Ví dụ: /api/tables/available?startTime=2026-12-06T19:00:00Z&endTime=2026-12-06T21:00:00Z&partySize=4
     */
    @GetMapping("/available")
    public ApiResponse<List<TableDtos.AvailableTable>> available(@RequestParam String startTime,
                                                                 @RequestParam String endTime,
                                                                 @RequestParam(defaultValue = "2") int partySize) {
        List<TableDtos.AvailableTable> tables =
                tableService.findAvailable(Instant.parse(startTime), Instant.parse(endTime), partySize);
        return ApiResponse.ok(tables);
    }

    @GetMapping
    public ApiResponse<List<TableDtos.TableResponse>> all() {
        return ApiResponse.ok(tableService.findAll());
    }
}
