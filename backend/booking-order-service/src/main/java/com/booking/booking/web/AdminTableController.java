package com.booking.booking.web;

import com.booking.booking.service.TableService;
import com.booking.booking.web.dto.TableDtos;
import com.booking.common.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * API quản trị bàn ăn (CRUD + quản lý QR). Yêu cầu quyền ADMIN/MANAGER ở gateway.
 */
@RestController
@RequestMapping("/api/admin/tables")
@RequiredArgsConstructor
public class AdminTableController {

    private final TableService tableService;

    @GetMapping
    public ApiResponse<List<TableDtos.AdminTableResponse>> all(
            @RequestParam(name = "includeDeleted", defaultValue = "false") boolean includeDeleted) {
        return ApiResponse.ok(tableService.findAllForAdmin(includeDeleted));
    }

    @PostMapping
    public ApiResponse<TableDtos.AdminTableResponse> create(
            @Valid @RequestBody TableDtos.CreateTableRequest request) {
        return ApiResponse.ok(tableService.create(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<TableDtos.AdminTableResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody TableDtos.UpdateTableRequest request) {
        return ApiResponse.ok(tableService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        tableService.softDelete(id);
        return ApiResponse.ok();
    }

    /** Sinh QR hoàn toàn mới (đổi UUID -> link cũ hết hiệu lực). */
    @PostMapping("/{id}/qr/regenerate")
    public ApiResponse<TableDtos.AdminTableResponse> regenerateQr(@PathVariable Long id) {
        return ApiResponse.ok(tableService.regenerateQr(id));
    }

    /** Chỉ render lại ảnh QR từ mã hiện tại (giữ nguyên link). */
    @PostMapping("/{id}/qr/regenerate-image")
    public ApiResponse<TableDtos.AdminTableResponse> regenerateQrImage(@PathVariable Long id) {
        return ApiResponse.ok(tableService.regenerateQrImage(id));
    }
}