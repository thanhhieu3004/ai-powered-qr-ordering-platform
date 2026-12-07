package com.booking.menu.service;

import com.booking.menu.ai.EmbeddingService;
import com.booking.menu.domain.Dish;
import com.booking.menu.repository.DishRepository;
import com.booking.menu.repository.DishVectorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RagSearchServiceTest {

    private EmbeddingService embeddingService;
    private DishRepository dishRepository;
    private RagSearchService ragSearchService;

    @BeforeEach
    void setUp() {
        embeddingService = mock(EmbeddingService.class);
        dishRepository = mock(DishRepository.class);
        DishVectorRepository vectorRepository = mock(DishVectorRepository.class);
        ragSearchService = new RagSearchService(embeddingService, vectorRepository, dishRepository);
        // Không có embedding model -> fallback text search
        when(embeddingService.embed(any())).thenReturn(Optional.empty());
    }

    @Test
    void filtersOutAllergens() {
        Dish seafood = dish("Hải sản soup", "Tôm cua soup", "shellfish");
        Dish veggie = dish("Rau củ soup", "Rau củ soup chay", null);
        when(dishRepository.findByActiveTrue()).thenReturn(List.of(seafood, veggie));

        List<Dish> results = ragSearchService.search("soup", List.of("shellfish"), 10);

        assertThat(results).extracting(Dish::getName).containsExactly("Rau củ soup");
    }

    @Test
    void returnsEmptyWhenNoTokenMatches() {
        Dish seafood = dish("Hải sản soup", "Tôm cua soup", "shellfish");
        when(dishRepository.findByActiveTrue()).thenReturn(List.of(seafood));

        assertThat(ragSearchService.search("pizza", List.of(), 10)).isEmpty();
    }

    private Dish dish(String name, String description, String allergens) {
        Dish dish = new Dish(name, description, 100000, 1L);
        dish.setAllergens(allergens);
        dish.setStock(10);
        return dish;
    }
}
