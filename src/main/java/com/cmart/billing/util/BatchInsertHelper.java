package com.cmart.billing.util;

import com.cmart.billing.entity.Product;
import com.cmart.billing.entity.ScanedQrcod;

public final class BatchInsertHelper {

    private BatchInsertHelper() {}

    public static ScanedQrcod toScanedQrcod(Product product, long timestampMillis, long userId) {
        ScanedQrcod entity = new ScanedQrcod();
        String code = (product.getQrCode() != null && !product.getQrCode().isBlank())
                ? product.getQrCode().trim()
                : String.valueOf(product.getProductId());
        entity.setqRcode(code);
        entity.setDateTime(timestampMillis);
        entity.setStatus(0);
        entity.setUserid(userId);
        return entity;
    }
}