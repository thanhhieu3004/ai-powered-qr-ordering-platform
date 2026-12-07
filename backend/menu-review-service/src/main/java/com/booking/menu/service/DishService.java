package com.booking.menu.service;

import com.booking.menu.ai.DishEmbeddingService;
import com.booking.menu.domain.Dish;
import com.booking.menu.repository.DishRepository;
import com.booking.menu.web.MenuMapper;
import com.booking.menu.web.dto.MenuDtos;
import com.booking.common.exception.BusinessException;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Nghiệp vụ món: CRUD + đồng bộ embedding + RAG search.
 */
@Service
public class DishService {

    private final DishRepository dishRepository;
    private final DishEmbeddingService dishEmbeddingService;
    private final PromoStockService promoStockService;
    private final RagSearchService ragSearchService;

    public DishService(DishRepository dishRepository,
                       DishEmbeddingService dishEmbeddingService,
                       PromoStockService promoStockService,
                       RagSearchService ragSearchService) {
        this.dishRepository = dishRepository;
        this.dishEmbeddingService = dishEmbeddingService;
        this.promoStockService = promoStockService;
        this.ragSearchService = ragSearchService;
    }

    public List<Dish> findAll() {
        return dishRepository.findAll();
    }

    public Dish get(String id) {
        return dishRepository.findById(id)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy món " + id));
    }

    public Dish create(MenuDtos.DishRequest request) {
        Dish dish = new Dish(request.name(), request.description(), request.price(), request.categoryId());
        apply(dish, request);
        Dish saved = dishRepository.save(dish);
        initializePromo(saved);
        dishEmbeddingService.embedDish(saved);
        return saved;
    }

    public Dish update(String id, MenuDtos.DishRequest request) {
        Dish dish = get(id);
        dish.setName(request.name());
        dish.setDescription(request.description());
        dish.setPrice(request.price());
        apply(dish, request);
        Dish saved = dishRepository.save(dish);
        initializePromo(saved);
        dishEmbeddingService.embedDish(saved);
        return saved;
    }

    public void delete(String id) {
        dishRepository.deleteById(id);
    }

    public List<Dish> ragSearch(String query, List<String> allergies, int limit) {
        return ragSearchService.search(query, allergies, limit);
    }

    private void apply(Dish dish, MenuDtos.DishRequest request) {
        dish.setCategoryId(request.categoryId());
        dish.setImageUrl(request.imageUrl());
        dish.setAllergens(MenuMapper.toCsv(request.allergens()));
        dish.setStock(request.stock());
        dish.setPromoStock(request.promoStock());
    }

    private void initializePromo(Dish dish) {
        if (dish.getPromoStock() > 0) {
            promoStockService.setStock(dish.getId(), dish.getPromoStock());
        }
    }
}
