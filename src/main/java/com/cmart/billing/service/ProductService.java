package com.cmart.billing.service;

import com.cmart.billing.entity.Product;
import com.cmart.billing.repository.ProductRepository;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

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
        String cleanName = (productName != null && !productName.isBlank()) ? productName.trim() : null;
        if (productId == null && cleanName == null) {
            return Collections.emptyList();
        }
        return productRepository.searchActiveProducts(productId, cleanName);
    }

    public Product getById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found: " + id));
    }
}
