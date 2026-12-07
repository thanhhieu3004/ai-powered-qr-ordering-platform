package com.booking.menu.repository;

import com.booking.menu.domain.Dish;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.StringJoiner;

/**
 * Truy cập cột {@code embedding vector(1536)} bằng native SQL (pgvector).
 *
 * <p>Không dùng JPA cho vector để giữ tương thích rộng và dùng trực tiếp toán tử
 * cosine {@code <=>} của pgvector.</p>
 */
@Repository
public class DishVectorRepository {

    private final JdbcTemplate jdbcTemplate;

    public DishVectorRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private static final RowMapper<Dish> DISH_MAPPER = (rs, rowNum) -> {
        Dish dish = new Dish();
        dish.setId(rs.getString("id"));
        dish.setName(rs.getString("name"));
        dish.setDescription(rs.getString("description"));
        dish.setCategoryId(rs.getObject("category_id", Long.class));
        dish.setPrice(rs.getLong("price"));
        dish.setImageUrl(rs.getString("image_url"));
        dish.setActive(rs.getBoolean("is_active"));
        dish.setAllergens(rs.getString("allergens"));
        dish.setStock(rs.getInt("stock"));
        dish.setPromoStock(rs.getInt("promo_stock"));
        return dish;
    };

    public void updateEmbedding(String dishId, float[] embedding) {
        jdbcTemplate.update("update dishes set embedding = cast(? as vector) where id = ?",
                toVectorLiteral(embedding), dishId);
    }

    public List<String> findIdsWithoutEmbedding() {
        return jdbcTemplate.queryForList("select id from dishes where embedding is null", String.class);
    }

    /**
     * Tìm món gần nghĩa nhất với vector truy vấn (cosine similarity).
     */
    public List<Dish> search(float[] queryVector, int limit) {
        String vector = toVectorLiteral(queryVector);
        return jdbcTemplate.query("""
                select id, name, description, category_id, price, image_url, is_active, allergens, stock, promo_stock
                from dishes
                where is_active = true and embedding is not null
                order by embedding <=> cast(? as vector)
                limit ?
                """, DISH_MAPPER, vector, limit);
    }

    private String toVectorLiteral(float[] embedding) {
        StringJoiner joiner = new StringJoiner(",", "[", "]");
        for (float value : embedding) {
            joiner.add(Float.toString(value));
        }
        return joiner.toString();
    }
}
