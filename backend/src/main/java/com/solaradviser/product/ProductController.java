package com.solaradviser.product;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.solaradviser.common.ApiException;

/** Products page: the products customers can see (hidden ones are left out). Open to everyone. */
@RestController
@RequestMapping("/api/v1/products")
public class ProductController {

    public record Category(String key, String label) {}

    private final ProductRepository products;

    public ProductController(ProductRepository products) {
        this.products = products;
    }

    @GetMapping
    public List<Product> list(@RequestParam(required = false) String category) {
        return products.list(true, parseCategory(category));
    }

    @GetMapping("/categories")
    public List<Category> categories() {
        return Arrays.stream(ProductCategory.values()).map(c -> new Category(c.name(), c.label())).toList();
    }

    static ProductCategory parseCategory(String category) {
        if (category == null || category.isBlank()) {
            return null;
        }
        try {
            return ProductCategory.valueOf(category.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "BAD_CATEGORY", "Unknown product type.");
        }
    }
}
