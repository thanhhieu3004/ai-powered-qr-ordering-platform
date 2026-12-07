package com.booking.menu.web;

import com.booking.menu.ai.DishEmbeddingService;
import com.booking.menu.ai.EmbeddingService;
import com.booking.menu.service.DishService;
import com.booking.menu.web.dto.MenuDtos;
import com.booking.common.dto.ApiResponse;
import jakarta.validation.Valid;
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

@RestController
@RequestMapping("/api/dishes")
public class DishController {

    private final DishService dishService;
    private final DishEmbeddingService dishEmbeddingService;
    private final EmbeddingService embeddingService;

    public DishController(DishService dishService,
                          DishEmbeddingService dishEmbeddingService,
                          EmbeddingService embeddingService) {
        this.dishService = dishService;
        this.dishEmbeddingService = dishEmbeddingService;
        this.embeddingService = embeddingService;
    }

    @GetMapping
    public ApiResponse<List<MenuDtos.DishResponse>> all() {
        return ApiResponse.ok(dishService.findAll().stream().map(MenuMapper::toDish).toList());
    }

    @GetMapping("/{id}")
    public ApiResponse<MenuDtos.DishResponse> get(@PathVariable String id) {
        return ApiResponse.ok(MenuMapper.toDish(dishService.get(id)));
    }

    @PostMapping
    public ApiResponse<MenuDtos.DishResponse> create(@Valid @RequestBody MenuDtos.DishRequest request) {
        return ApiResponse.ok(MenuMapper.toDish(dishService.create(request)));
    }

    @PutMapping("/{id}")
    public ApiResponse<MenuDtos.DishResponse> update(@PathVariable String id,
                                                     @Valid @RequestBody MenuDtos.DishRequest request) {
        return ApiResponse.ok(MenuMapper.toDish(dishService.update(id, request)));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable String id) {
        dishService.delete(id);
        return ApiResponse.ok();
    }

    /**
     * Tìm món theo mô tả tự nhiên (RAG) + lọc dị ứng.
     */
    @GetMapping("/rag")
    public ApiResponse<List<MenuDtos.DishResponse>> rag(@RequestParam String query,
                                                        @RequestParam(required = false) List<String> allergies,
                                                        @RequestParam(defaultValue = "10") int limit) {
        return ApiResponse.ok(dishService.ragSearch(query, allergies, limit).stream().map(MenuMapper::toDish).toList());
    }

    /**
     * Đồng bộ embedding cho các món chưa có vector (cần OPENAI_API_KEY).
     */
    @PostMapping("/sync-embedding")
    public ApiResponse<MenuDtos.SyncEmbeddingResponse> syncEmbedding() {
        int processed = dishEmbeddingService.syncMissing();
        return ApiResponse.ok(new MenuDtos.SyncEmbeddingResponse(processed, embeddingService.available()));
    }
}
