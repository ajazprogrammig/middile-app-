package com.cmart.billing.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;

public class AddBatchRequest {

    @JsonProperty("batch_id")
    @JsonAlias({"batchId"})
    private String batchId;

    @JsonProperty("total_sale_prouct")
    @JsonAlias({"total_sale_product", "totalSaleProduct"})
    private Integer totalSaleProduct;

    public String getBatchId() {
        return batchId;
    }

    public void setBatchId(String batchId) {
        this.batchId = batchId;
    }

    public Integer getTotalSaleProduct() {
        return totalSaleProduct;
    }

    public void setTotalSaleProduct(Integer totalSaleProduct) {
        this.totalSaleProduct = totalSaleProduct;
    }
}