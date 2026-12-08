package com.cmart.billing.controller;

import com.cmart.billing.entity.Product;
import com.cmart.billing.service.ProductService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/products")
@CrossOrigin(origins = "*")
public class ProductController {

  private final ProductService productService;

  public ProductController(ProductService productService) {
    this.productService = productService;
  }

  @PostMapping
  public ResponseEntity<Product> create(@RequestBody Product product) {
    return ResponseEntity.status(HttpStatus.CREATED).body(productService.createProduct(product));
  }

  @GetMapping("/search")
  public ResponseEntity<List<Product>> search(
          @RequestParam(value = "productId", required = false) Long productId,
          @RequestParam(value = "productName", required = false) String productName) {
    return ResponseEntity.ok(productService.searchProducts(productId, productName));
  }

  @GetMapping("/{id}")
  public ResponseEntity<Product> getById(@PathVariable Long id) {
    return ResponseEntity.ok(productService.getById(id));
  }
}