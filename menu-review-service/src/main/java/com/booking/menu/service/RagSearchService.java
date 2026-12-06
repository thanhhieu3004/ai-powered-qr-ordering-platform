package com.booking.menu.service;

import com.booking.menu.ai.EmbeddingService;
import com.booking.menu.domain.Dish;
import com.booking.menu.repository.DishRepository;
import com.booking.menu.repository.DishVectorRepository;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * RAG search: tìm món theo mô tả tự nhiên, lọc theo dị ứng.
 *
 * <p>Nếu có embedding model -&gt; tìm bằng pgvector (cosine). Ngược lại fallback tìm theo
 * từ khoá trên name/description để vẫn demo được khi chưa có OpenAI key.</p>
 */
@Service
public class RagSearchService {

    private final EmbeddingService embeddingService;
    private final DishVectorRepository dishVectorRepository;
    private final DishRepository dishRepository;

    public RagSearchService(EmbeddingService embeddingService,
                            DishVectorRepository dishVectorRepository,
                            DishRepository dishRepository) {
        this.embeddingService = embeddingService;
        this.dishVectorRepository = dishVectorRepository;
        this.dishRepository = dishRepository;
    }

    public List<Dish> search(String query, List<String> allergies, int limit) {
        int safeLimit = Math.max(limit, 1);
        int candidateLimit = safeLimit * 3;
        Optional<float[]> vector = embeddingService.embed(query);

        List<Dish> candidates = vector
                .map(v -> dishVectorRepository.search(v, candidateLimit))
                .orElseGet(() -> textSearch(query, candidateLimit));

        List<String> avoid = allergies == null ? List.of() : allergies;
        return candidates.stream()
                .filter(dish -> !containsAnyAllergen(dish, avoid))
                .limit(safeLimit)
                .toList();
    }

    private List<Dish> textSearch(String query, int limit) {
        List<String> tokens = Arrays.stream(query.toLowerCase(Locale.ROOT).split("\\s+"))
                .filter(token -> token.length() > 1)
                .toList();
        return dishRepository.findByActiveTrue().stream()
                .filter(dish -> matchesAnyToken(dish, tokens))
                .limit(limit)
                .toList();
    }

    private boolean matchesAnyToken(Dish dish, List<String> tokens) {
        if (tokens.isEmpty()) {
            return true;
        }
        String haystack = ((dish.getName() == null ? "" : dish.getName()) + " "
                + (dish.getDescription() == null ? "" : dish.getDescription()))
                .toLowerCase(Locale.ROOT);
        return tokens.stream().anyMatch(haystack::contains);
    }

    private boolean containsAnyAllergen(Dish dish, List<String> allergies) {
        if (allergies.isEmpty() || dish.getAllergens() == null || dish.getAllergens().isBlank()) {
            return false;
        }
        List<String> dishAllergens = Arrays.stream(dish.getAllergens().toLowerCase(Locale.ROOT).split(","))
                .map(String::trim)
                .toList();
        return allergies.stream()
                .map(allergen -> allergen.toLowerCase(Locale.ROOT).trim())
                .anyMatch(dishAllergens::contains);
    }
}
