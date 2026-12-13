package com.cmart.billing.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class BatchLookupService {

    private final JdbcTemplate jdbcTemplate;

    public BatchLookupService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Map<String, Object> lookupByQrCode(String qrOrProductId) {
        String clean = qrOrProductId != null ? qrOrProductId.trim() : "";

        // 1. Find matching product row by qr_code or product_id
        String findSql = """
            SELECT p.product_id, p.batch_id, p.qr_code, p.product_name, p.mrp, p.sale_amount
            FROM product p
            LEFT JOIN scaned_qrcod s ON s.q_rcode = p.qr_code
            WHERE (TRIM(p.qr_code) = ? OR CAST(p.product_id AS CHAR) = ?)
              AND p.is_active = 1
              AND (p.is_deleted IS NULL OR p.is_deleted = 0)
              AND s.q_rcode is null
            LIMIT 1
            """;

        List rows = jdbcTemplate.queryForList(findSql, clean, clean);

        if (rows.isEmpty()) {
            return Map.of("found", false, "qrCode", clean, "totalProducts", 0, "batchCount", 0);
        }

        Map<String, Object> r = (Map<String, Object>) rows.get(0);
        String productId = r.get("product_id") != null ? String.valueOf(r.get("product_id")) : clean;
        String batchId = r.get("batch_id") != null ? String.valueOf(r.get("batch_id")).trim() : "-";
        String foundQr = r.get("qr_code") != null ? String.valueOf(r.get("qr_code")).trim() : clean;
        String productName = r.get("product_name") != null ? String.valueOf(r.get("product_name")).trim() : "Item";
        BigDecimal mrp = r.get("mrp") != null ? new BigDecimal(String.valueOf(r.get("mrp"))) : BigDecimal.ZERO;
        BigDecimal salePrice = r.get("sale_amount") != null ? new BigDecimal(String.valueOf(r.get("sale_amount"))) : BigDecimal.ZERO;

        // 2. Count all active products in this batch_id (e.g. 200)
        int totalProducts = 1;
        if (!batchId.isEmpty() && !"-".equals(batchId)) {
            Integer countVal = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM product p
                LEFT JOIN scaned_qrcod s ON s.q_rcode = p.qr_code
                WHERE TRIM(p.batch_id) = ?
                  AND p.is_active = 1
                  AND (p.is_deleted IS NULL OR p.is_deleted = 0)
                  AND s.q_rcode is null
                """,
                    Integer.class,
                    batchId
            );
            if (countVal != null) {
                totalProducts = countVal;
            }
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("found", true);
        body.put("qrCode", foundQr);
        body.put("batchId", batchId);
        body.put("productId", productId);
        body.put("productName", productName);
        body.put("mrp", mrp);
        body.put("salePrice", salePrice);
        body.put("totalProducts", totalProducts);
        body.put("batchCount", totalProducts);
        return body;
    }

    public Timestamp deactivateLoginSession(String token, Long loginId) {
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        if (token != null && !token.isBlank()) {
            jdbcTemplate.update(
                    "UPDATE login SET log_out_time = ?, is_active = 0 WHERE session_token = ? AND log_out_time IS NULL",
                    now, token.trim()
            );
        } else if (loginId != null) {
            jdbcTemplate.update(
                    "UPDATE login SET log_out_time = ?, is_active = 0 WHERE login_id = ? AND log_out_time IS NULL",
                    now, loginId
            );
        }
        return now;
    }
}