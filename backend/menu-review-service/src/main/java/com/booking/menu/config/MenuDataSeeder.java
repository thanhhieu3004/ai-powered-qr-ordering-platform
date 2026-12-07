package com.booking.menu.config;

import com.booking.menu.domain.Category;
import com.booking.menu.domain.Dish;
import com.booking.menu.repository.CategoryRepository;
import com.booking.menu.repository.DishRepository;
import com.booking.menu.service.PromoStockService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Seed danh mục + món mẫu và khởi tạo suất khuyến mãi trong Redis (tiện demo RAG).
 * Tắt bằng {@code app.seed-menu.enabled=false}.
 */
@Configuration
@ConditionalOnProperty(name = "app.seed-menu.enabled", havingValue = "true", matchIfMissing = true)
public class MenuDataSeeder {

    private static final Logger log = LoggerFactory.getLogger(MenuDataSeeder.class);

    @Bean
    public ApplicationRunner seedMenu(CategoryRepository categoryRepository,
                                      DishRepository dishRepository,
                                      PromoStockService promoStockService) {
        return args -> {
            if (dishRepository.count() > 0) {
                return;
            }
            Category appetizer = categoryRepository.save(new Category("Khai vị", "Món khai vị nhẹ nhàng", 1));
            Category main = categoryRepository.save(new Category("Món chính", "Món chính no bụng", 2));
            Category seafood = categoryRepository.save(new Category("Hải sản", "Hải sản tươi sống", 3));
            Category vegetarian = categoryRepository.save(new Category("Món chay", "Rau củ thanh đạm", 4));
            Category dessert = categoryRepository.save(new Category("Tráng miệng", "Ngọt ngào kết thúc", 5));

            List<Dish> dishes = List.of(
                    dish("Gỏi cuốn tôm thịt", "Cuốn tươi với tôm, thịt heo và rau sống, chấm tương đậu",
                            59000, appetizer.getId(), "shellfish", 60, 10),
                    dish("Chả giò hải sản", "Chả giò chiên giòn nhân tôm cua, ăn kèm nước mắm",
                            69000, appetizer.getId(), "shellfish,gluten", 40, 0),
                    dish("Bò bít tết sốt tiêu đen", "Thăn bò nướng vừa, sốt tiêu đen đậm đà, khoai tây nghiền",
                            189000, main.getId(), null, 30, 5),
                    dish("Cơm gà Hội An", "Cơm nghệ vàng ươm với gà xé và rau thơm",
                            79000, main.getId(), null, 50, 0),
                    dish("Mì xào bò cay", "Mì xào bò, ớt và rau củ, vị cay nồng",
                            89000, main.getId(), "gluten", 45, 8),
                    dish("Tôm hùm nướng bơ tỏi", "Tôm hùm tươi nướng bơ tỏi thơm lừng",
                            690000, seafood.getId(), "shellfish", 12, 2),
                    dish("Cá hồi áp chảo", "Cá hồi Na Uy áp chảo, sốt chanh dây",
                            259000, seafood.getId(), "fish", 25, 0),
                    dish("Nem chay chấm tương", "Nem chay giòn từ nấm và rau củ, không cay",
                            49000, vegetarian.getId(), null, 55, 6),
                    dish("Đậu hũ sốt nấm", "Đậu hũ non sốt nấm hương thanh đạm, không cay",
                            45000, vegetarian.getId(), "soy", 60, 0),
                    dish("Kem dừa trái", "Kem dừa mát lạnh dùng trong trái dừa",
                            39000, dessert.getId(), null, 80, 15),
                    dish("Bánh flan cà phê", "Bánh flan mềm mịn với sốt cà phê",
                            35000, dessert.getId(), "egg,milk", 70, 0)
            );
            dishRepository.saveAll(dishes);
            dishes.stream()
                    .filter(d -> d.getPromoStock() > 0)
                    .forEach(d -> promoStockService.setStock(d.getId(), d.getPromoStock()));
            log.info("Đã seed {} danh mục và {} món mẫu", 5, dishes.size());
        };
    }

    private Dish dish(String name, String description, long price, Long categoryId,
                      String allergens, int stock, int promoStock) {
        Dish dish = new Dish(name, description, price, categoryId);
        dish.setAllergens(allergens);
        dish.setStock(stock);
        dish.setPromoStock(promoStock);
        return dish;
    }
}
