package com.booking.menu.web;

import com.booking.menu.service.ComboService;
import com.booking.menu.web.dto.MenuDtos;
import com.booking.common.dto.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/combos")
public class ComboController {

    private final ComboService comboService;

    public ComboController(ComboService comboService) {
        this.comboService = comboService;
    }

    @GetMapping
    public ApiResponse<List<MenuDtos.ComboResponse>> all() {
        return ApiResponse.ok(comboService.findAll().stream().map(MenuMapper::toCombo).toList());
    }

    @GetMapping("/{id}")
    public ApiResponse<MenuDtos.ComboResponse> get(@PathVariable Long id) {
        return ApiResponse.ok(MenuMapper.toCombo(comboService.get(id)));
    }

    @PostMapping
    public ApiResponse<MenuDtos.ComboResponse> create(@Valid @RequestBody MenuDtos.ComboRequest request) {
        return ApiResponse.ok(MenuMapper.toCombo(comboService.create(request)));
    }
}
