package com.qro.menu.service;

import com.qro.common.exception.BusinessException;
import com.qro.menu.domain.Combo;
import com.qro.menu.domain.ComboDetail;
import com.qro.menu.repository.ComboRepository;
import com.qro.menu.web.dto.MenuDtos;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ComboService {

    private final ComboRepository comboRepository;

    public ComboService(ComboRepository comboRepository) {
        this.comboRepository = comboRepository;
    }

    public List<Combo> findAll() {
        return comboRepository.findAll();
    }

    public Combo get(Long id) {
        return comboRepository.findById(id)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy combo " + id));
    }

    @Transactional
    public Combo create(MenuDtos.ComboRequest request) {
        Combo combo = new Combo(request.name(), request.description(), request.discountPercent());
        if (request.items() != null) {
            request.items().forEach(item -> combo.getDetails().add(new ComboDetail(item.dishId(), item.quantity())));
        }
        return comboRepository.save(combo);
    }
}
