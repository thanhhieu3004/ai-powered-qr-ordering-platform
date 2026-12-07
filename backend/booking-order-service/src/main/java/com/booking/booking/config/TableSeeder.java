package com.booking.booking.config;

import com.booking.booking.domain.RestaurantTable;
import com.booking.booking.repository.TableRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * Seed vài bàn mẫu khi DB trống (tiện demo). Tắt bằng {@code app.seed-tables.enabled=false}.
 */
@Configuration
@ConditionalOnProperty(name = "app.seed-tables.enabled", havingValue = "true", matchIfMissing = true)
public class TableSeeder {

    private static final Logger log = LoggerFactory.getLogger(TableSeeder.class);

    @Bean
    public ApplicationRunner seedTables(TableRepository tableRepository) {
        return args -> {
            if (tableRepository.count() > 0) {
                return;
            }
            List<RestaurantTable> tables = new ArrayList<>();
            for (int i = 1; i <= 12; i++) {
                int capacity = i % 3 == 0 ? 6 : (i % 2 == 0 ? 4 : 2);
                tables.add(new RestaurantTable(1L, 1L, "B%02d".formatted(i), capacity));
            }
            tableRepository.saveAll(tables);
            log.info("Đã seed {} bàn mẫu", tables.size());
        };
    }
}
