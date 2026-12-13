package com.cmart.billing.service;

import com.cmart.billing.dto.AddBatchRequest;
import com.cmart.billing.entity.Product;
import com.cmart.billing.entity.ScanedQrcod;
import com.cmart.billing.repository.ProductRepository;
import com.cmart.billing.repository.ScanedQrcodRepository;
import com.cmart.billing.util.BatchInsertHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class BatchSaleService {

    private final ProductRepository productRepository;
    private final ScanedQrcodRepository scanedQrcodRepository;

    public BatchSaleService(ProductRepository productRepository,
                            ScanedQrcodRepository scanedQrcodRepository) {
        this.productRepository = productRepository;
        this.scanedQrcodRepository = scanedQrcodRepository;
    }

    @Transactional
    public BatchSaleOutcome processBatchSale(AddBatchRequest req, Long sessionUserId) {
        String batchId = req != null && req.getBatchId() != null ? req.getBatchId().trim() : "";
        Integer requestedCount = req != null ? req.getTotalSaleProduct() : null;

        if (batchId.isEmpty()) {
            return new BatchSaleOutcome(400, Map.of("message", "batch_id is required"));
        }
        if (requestedCount == null || requestedCount <= 0) {
            return new BatchSaleOutcome(400, Map.of("message", "total_sale_prouct must be greater than 0"));
        }
        if (sessionUserId == null) {
            return new BatchSaleOutcome(401, Map.of("message", "User session not found"));
        }

        int availableCount = productRepository.countActiveBatchProducts(batchId);
        if (availableCount == 0) {
            return new BatchSaleOutcome(404, Map.of("message", "No active products found for batch_id: " + batchId));
        }
        if (requestedCount > availableCount) {
            return new BatchSaleOutcome(400, Map.of(
                    "message", "Requested count (" + requestedCount + ") exceeds available (" + availableCount + ")"
            ));
        }

        List<Product> products = productRepository.findActiveBatchProductsLimit(batchId, requestedCount);
        long now = System.currentTimeMillis();
        int inserted = 0;
        int skippedDuplicate = 0;

        for (Product p : products) {
            ScanedQrcod candidate = BatchInsertHelper.toScanedQrcod(p, now, sessionUserId);
            if (scanedQrcodRepository.existsByqRcode(candidate.getqRcode())) {
                skippedDuplicate++;
                continue;
            }
            scanedQrcodRepository.save(candidate);
            inserted++;
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("batch_id", batchId);
        body.put("total_sale_prouct", requestedCount);
        body.put("insertedCount", inserted);
        body.put("skippedDuplicateCount", skippedDuplicate);
        body.put("status", 0);
        body.put("userid", sessionUserId);
        return new BatchSaleOutcome(201, body);
    }

    public record BatchSaleOutcome(int statusCode, Map<String, Object> body) {}
}