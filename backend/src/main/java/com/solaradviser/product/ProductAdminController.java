package com.solaradviser.product;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.solaradviser.common.ApiException;

import jakarta.validation.Valid;

/** Admin page: add, change, hide and delete products. ADMIN role only (see SecurityConfig). */
@RestController
@RequestMapping("/api/v1/admin/products")
public class ProductAdminController {

    private final ProductRepository products;

    public ProductAdminController(ProductRepository products) {
        this.products = products;
    }

    /** All products, hidden ones included. */
    @GetMapping
    public List<Product> list(@RequestParam(required = false) String category) {
        return products.list(false, ProductController.parseCategory(category));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Product create(@Valid @RequestBody ProductRequest request) {
        return products.insert(request);
    }

    @PutMapping("/{id}")
    public Product update(@PathVariable long id, @Valid @RequestBody ProductRequest request) {
        return products.update(id, request).orElseThrow(ProductAdminController::notFound);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        if (!products.delete(id)) {
            throw notFound();
        }
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", "This product does not exist (any more).");
    }
}
