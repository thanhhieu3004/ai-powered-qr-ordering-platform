package com.booking.menu.web;

import com.booking.menu.service.CategoryService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public ApiResponse<List<MenuDtos.CategoryResponse>> all() {
        return ApiResponse.ok(categoryService.findAll().stream().map(MenuMapper::toCategory).toList());
    }

    @PostMapping
    public ApiResponse<MenuDtos.CategoryResponse> create(@Valid @RequestBody MenuDtos.CategoryRequest request) {
        return ApiResponse.ok(MenuMapper.toCategory(categoryService.create(request)));
    }

    @PutMapping("/{id}")
    public ApiResponse<MenuDtos.CategoryResponse> update(@PathVariable Long id,
                                                         @Valid @RequestBody MenuDtos.CategoryRequest request) {
        return ApiResponse.ok(MenuMapper.toCategory(categoryService.update(id, request)));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        categoryService.delete(id);
        return ApiResponse.ok();
    }
}
