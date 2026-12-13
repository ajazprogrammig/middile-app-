package com.cmart.billing.service;

import com.cmart.billing.entity.Product;
import com.cmart.billing.repository.ProductRepository;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public Product createProduct(Product product) {
        product.setActive(true);
        return productRepository.save(product);
    }

    public List<Product> searchProducts(Long productId, String productName) {
        String cleanName = (productName != null && !productName.isBlank())
                ? productName.trim().toLowerCase(Locale.ROOT)
                : null;
        if (productId == null && cleanName == null) {
            return Collections.emptyList();
        }
        return productRepository.findAll().stream()
                .filter(p -> p.getIsActive() == null || p.getIsActive() == 1)
                .filter(p -> p.getIsDeleted() == null || p.getIsDeleted() == 0)
                .filter(p -> productId == null || productId.equals(p.getProductId()))
                .filter(p -> cleanName == null || (p.getProductName() != null
                        && p.getProductName().toLowerCase(Locale.ROOT).contains(cleanName)))
                .collect(Collectors.toList());
    }

    public Product getById(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("Product id is required");
        }
        return productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found: " + id));
    }
}

