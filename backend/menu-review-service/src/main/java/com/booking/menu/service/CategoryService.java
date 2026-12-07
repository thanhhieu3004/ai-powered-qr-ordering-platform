package com.booking.menu.service;

import com.booking.common.exception.BusinessException;
import com.booking.menu.domain.Category;
import com.booking.menu.repository.CategoryRepository;
import com.booking.menu.web.dto.MenuDtos;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    public List<Category> findAll() {
        return categoryRepository.findAllByOrderByDisplayOrderAsc();
    }

    public Category create(MenuDtos.CategoryRequest request) {
        return categoryRepository.save(new Category(request.name(), request.description(), request.displayOrder()));
    }

    public Category update(Long id, MenuDtos.CategoryRequest request) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy danh mục " + id));
        category.setName(request.name());
        category.setDescription(request.description());
        category.setDisplayOrder(request.displayOrder());
        return categoryRepository.save(category);
    }

    public void delete(Long id) {
        categoryRepository.deleteById(id);
    }
}
