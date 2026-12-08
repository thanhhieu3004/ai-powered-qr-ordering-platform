package com.booking.booking.web;

import com.booking.booking.service.TableQrService;
import com.booking.booking.service.TableService;
import com.booking.booking.stream.TableStatusStream;
import com.booking.booking.web.dto.TableDtos;
import com.booking.common.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/tables")
@RequiredArgsConstructor
public class TableController {

    private final TableService tableService;
    private final TableQrService tableQrService;
    private final TableStatusStream tableStatusStream;

    @GetMapping
    public ApiResponse<List<TableDtos.TableResponse>> all() {
        return ApiResponse.ok(tableService.findAll());
    }

    /**
     * Tra cứu bàn theo mã QR - dùng cho trang gọi món công khai sau khi khách quét QR.
     */
    @GetMapping("/by-qr/{qrCode}")
    public ApiResponse<TableDtos.TableResponse> byQrCode(@PathVariable UUID qrCode) {
        return ApiResponse.ok(tableService.findByQrCode(qrCode));
    }

    /**
     * Ảnh QR dạng PNG để tải/in: /api/tables/{id}/qr.png
     */
    @GetMapping(value = "/{id}/qr", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> qrImage(@PathVariable Long id) {
        String content = tableQrService.orderUrl(tableService.requireTable(id).getQrCode());
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .body(tableQrService.toPng(content, 480));
    }

    /**
     * SSE stream trạng thái bàn/đơn realtime cho khách đang gọi món tại bàn.
     */
    @GetMapping(value = "/{id}/status", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter status(@PathVariable Long id) {
        tableService.requireTable(id);
        return tableStatusStream.register(id);
    }
}
