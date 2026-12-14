package com.solaradviser.product;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class ProductRepository {

    private static final RowMapper<Product> MAPPER = ProductRepository::mapRow;

    // Same type together, then smallest size first
    private static final String ORDER = " ORDER BY category, coalesce(va, 0), coalesce(kw, 0), coalesce(battery_kwh, 0), "
            + "coalesce(battery_ah, 0), coalesce(panel_watts, 0), name, id";

    private final JdbcTemplate jdbc;

    public ProductRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** activeOnly: what customers see. category: null = all types. */
    public List<Product> list(boolean activeOnly, ProductCategory category) {
        String where = " WHERE (? OR active) AND (?::text IS NULL OR category = ?)";
        String cat = category == null ? null : category.name();
        return jdbc.query("SELECT * FROM products" + where + ORDER, MAPPER, !activeOnly, cat, cat);
    }

    public Optional<Product> findById(long id) {
        return jdbc.query("SELECT * FROM products WHERE id = ?", MAPPER, id).stream().findFirst();
    }

    public Product insert(ProductRequest r) {
        return jdbc.queryForObject("INSERT INTO products (category, name, description, va, kw, system_volts, battery_ah, "
                        + "battery_kwh, panel_watts, warranty, price, active) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING *",
                MAPPER, r.category().name(), r.name().trim(), blankToNull(r.description()), r.va(), r.kw(), r.systemVolts(),
                r.batteryAh(), r.batteryKwh(), r.panelWatts(), blankToNull(r.warranty()), r.price(),
                r.active() == null || r.active());
    }

    public Optional<Product> update(long id, ProductRequest r) {
        return jdbc.query("UPDATE products SET category = ?, name = ?, description = ?, va = ?, kw = ?, system_volts = ?, "
                        + "battery_ah = ?, battery_kwh = ?, panel_watts = ?, warranty = ?, price = ?, active = ?, updated_at = now() "
                        + "WHERE id = ? RETURNING *",
                MAPPER, r.category().name(), r.name().trim(), blankToNull(r.description()), r.va(), r.kw(), r.systemVolts(),
                r.batteryAh(), r.batteryKwh(), r.panelWatts(), blankToNull(r.warranty()), r.price(),
                r.active() == null || r.active(), id).stream().findFirst();
    }

    public boolean delete(long id) {
        return jdbc.update("DELETE FROM products WHERE id = ?", id) > 0;
    }

    private static Product mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new Product(
                rs.getLong("id"),
                ProductCategory.valueOf(rs.getString("category")),
                rs.getString("name"),
                rs.getString("description"),
                (Integer) rs.getObject("va"),
                toDouble(rs.getBigDecimal("kw")),
                toDouble(rs.getBigDecimal("system_volts")),
                (Integer) rs.getObject("battery_ah"),
                toDouble(rs.getBigDecimal("battery_kwh")),
                (Integer) rs.getObject("panel_watts"),
                rs.getString("warranty"),
                (Integer) rs.getObject("price"),
                rs.getBoolean("active"));
    }

    private static Double toDouble(BigDecimal v) {
        return v == null ? null : v.doubleValue();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
