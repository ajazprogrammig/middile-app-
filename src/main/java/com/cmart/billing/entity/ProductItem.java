package com.cmart.billing.entity;

import com.cmart.billing.util.QrCodeGenerator;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "product")
public class ProductItem {

    @Id
    @Column(name = "qr_code", nullable = false, length = 255, unique = true)
    private String qrCode;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "batch_id", nullable = false, length = 50)
    private String batchId;

    @Column(name = "product_name", nullable = false, length = 255)
    private String productName;

    @Lob
    @Column(name = "qr_image", nullable = false, columnDefinition = "LONGBLOB")
    private byte[] qrImage;

    @Column(name = "created_by", length = 255)
    private String createdBy;

    @Column(name = "created_datetime")
    private LocalDateTime createdDatetime;

    @Column(name = "update_by", length = 255)
    private String updateBy;

    @Column(name = "updated_datetime")
    private LocalDateTime updatedDatetime;

    @Column(name = "is_active")
    private Integer isActive = 1;

    @Column(name = "is_deleted")
    private Integer isDeleted = 0;

    @Column(name = "price_1", nullable = false, precision = 38, scale = 2)
    private BigDecimal price1 = BigDecimal.ZERO;

    @Column(name = "price_2", nullable = false, precision = 38, scale = 2)
    private BigDecimal price2 = BigDecimal.ZERO;

    @Column(name = "discount_percent", precision = 38, scale = 2)
    private BigDecimal discountPercent = BigDecimal.ZERO;

    @Column(name = "mrp", precision = 38, scale = 2)
    private BigDecimal mrp = BigDecimal.ZERO;

    @Column(name = "nop")
    private Integer nop = 1;

    @Column(name = "profit_percent", precision = 38, scale = 2)
    private BigDecimal profitPercent = BigDecimal.ZERO;

    @Column(name = "purchase_amount", precision = 38, scale = 2)
    private BigDecimal purchaseAmount = BigDecimal.ZERO;

    @Column(name = "sale_amount", precision = 38, scale = 2)
    private BigDecimal saleAmount = BigDecimal.ZERO;

    @Column(name = "category", length = 100)
    private String category;

    @Column(name = "brand", length = 100)
    private String brand;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Transient
    private String categoryCode;

    @Transient
    private String brandCode;

    @Transient
    private String supplierName;

    @Transient
    private String invoiceNo;

    @Transient
    private String purchaseDateTime;

    @Transient
    private String manufacturingDateTime;

    @Transient
    private String expiryDateTime;

    @Transient
    private Double stockQty;

    @Transient
    private Double numberOfProduct;

    @Transient
    private String productCode;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdDatetime == null) {
            this.createdDatetime = now;
        }
        this.updatedDatetime = now;
        if (this.isActive == null) {
            this.isActive = 1;
        }
        if (this.isDeleted == null) {
            this.isDeleted = 0;
        }
        if (this.nop == null || this.nop <= 0) {
            this.nop = 1;
        }
        if (this.price1 == null) {
            this.price1 = BigDecimal.ZERO;
        }
        if (this.price2 == null) {
            this.price2 = BigDecimal.ZERO;
        }
        ensureQrImageGenerated();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedDatetime = LocalDateTime.now();
        if (this.isActive == null) {
            this.isActive = 1;
        }
        if (this.isDeleted == null) {
            this.isDeleted = 0;
        }
        ensureQrImageGenerated();
    }

    public void ensureQrImageGenerated() {
        if (this.qrImage != null && this.qrImage.length > 0) {
            return;
        }
        if (this.qrCode == null || this.qrCode.isBlank()) {
            return;
        }
        String effectiveName = (this.productName != null && !this.productName.isBlank())
                ? this.productName
                : (this.qrCode);
        String effectiveBatch = this.batchId != null ? this.batchId : "";
        String effectiveMrp = this.mrp != null ? this.mrp.toPlainString() : "0";
        BigDecimal effectiveSaleBd = getSalePrice() != null ? getSalePrice() : BigDecimal.ZERO;

        this.qrImage = QrCodeGenerator.generateProductQrPng(
                this.qrCode,
                effectiveName,
                effectiveBatch,
                effectiveMrp,
                effectiveSaleBd.toPlainString(),
                300
        );
    }

    private static BigDecimal toBigDecimal(double val) {
        return BigDecimal.valueOf(val);
    }

    private static double toDouble(BigDecimal val) {
        return val == null ? 0.0 : val.doubleValue();
    }

    public String getQrCode() { return qrCode; }
    public void setQrCode(String qrCode) { this.qrCode = qrCode; }

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }

    public String getBatchId() { return batchId; }
    public void setBatchId(String batchId) { this.batchId = batchId; }

    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }

    public byte[] getQrImage() { return qrImage; }
    public void setQrImage(byte[] qrImage) { this.qrImage = qrImage; }

    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }

    public LocalDateTime getCreatedDatetime() { return createdDatetime; }
    public void setCreatedDatetime(LocalDateTime createdDatetime) { this.createdDatetime = createdDatetime; }

    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }

    public LocalDateTime getUpdatedDatetime() { return updatedDatetime; }
    public void setUpdatedDatetime(LocalDateTime updatedDatetime) { this.updatedDatetime = updatedDatetime; }

    public Integer getIsActive() { return isActive; }
    public void setIsActive(Integer isActive) { this.isActive = isActive; }

    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }

    public BigDecimal getPrice1() { return price1; }
    public void setPrice1(BigDecimal price1) { this.price1 = price1; }

    public BigDecimal getPrice2() { return price2; }
    public void setPrice2(BigDecimal price2) { this.price2 = price2; }

    public BigDecimal getDiscountPercent() { return discountPercent; }
    public void setDiscountPercent(BigDecimal discountPercent) { this.discountPercent = discountPercent; }
    public void setDiscountPercentage(BigDecimal discountPercentage) { this.discountPercent = discountPercentage; }
    public void setDiscountPercentage(double discountPercentage) { this.discountPercent = toBigDecimal(discountPercentage); }
    public BigDecimal getDiscountPercentage() { return discountPercent; }

    public BigDecimal getMrp() { return mrp; }
    public void setMrp(BigDecimal mrp) { this.mrp = mrp; }
    public void setMrp(double mrp) { this.mrp = toBigDecimal(mrp); }

    public Integer getNop() { return nop; }
    public void setNop(Integer nop) { this.nop = nop; }

    public BigDecimal getProfitPercent() { return profitPercent; }
    public void setProfitPercent(BigDecimal profitPercent) { this.profitPercent = profitPercent; }
    public void setProfitPercentage(BigDecimal profitPercentage) { this.profitPercent = profitPercentage; }
    public void setProfitPercentage(double profitPercentage) { this.profitPercent = toBigDecimal(profitPercentage); }
    public BigDecimal getProfitPercentage() { return profitPercent; }

    public BigDecimal getPurchaseAmount() { return purchaseAmount; }
    public void setPurchaseAmount(BigDecimal purchaseAmount) { this.purchaseAmount = purchaseAmount; }
    public void setPurchaseAmount(double purchaseAmount) { this.purchaseAmount = toBigDecimal(purchaseAmount); }

    public BigDecimal getSaleAmount() { return saleAmount; }
    public void setSaleAmount(BigDecimal saleAmount) { this.saleAmount = saleAmount; }
    public void setSaleAmount(double saleAmount) { this.saleAmount = toBigDecimal(saleAmount); }

    public BigDecimal getSalePrice() { return saleAmount != null ? saleAmount : price2; }
    public void setSalePrice(BigDecimal salePrice) {
        this.saleAmount = salePrice;
        this.price2 = salePrice;
    }
    public void setSalePrice(double salePrice) {
        BigDecimal bdVal = toBigDecimal(salePrice);
        this.saleAmount = bdVal;
        this.price2 = bdVal;
    }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getCategoryName() { return category; }
    public void setCategoryName(String categoryName) { this.category = categoryName; }

    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }
    public String getBrandName() { return brand; }
    public void setBrandName(String brandName) { this.brand = brandName; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }

    public String getBrandCode() { return brandCode; }
    public void setBrandCode(String brandCode) { this.brandCode = brandCode; }

    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }

    public String getInvoiceNo() { return invoiceNo; }
    public void setInvoiceNo(String invoiceNo) { this.invoiceNo = invoiceNo; }

    public String getPurchaseDateTime() { return purchaseDateTime; }
    public void setPurchaseDateTime(String purchaseDateTime) { this.purchaseDateTime = purchaseDateTime; }

    public String getManufacturingDateTime() { return manufacturingDateTime; }
    public void setManufacturingDateTime(String manufacturingDateTime) { this.manufacturingDateTime = manufacturingDateTime; }

    public String getExpiryDateTime() { return expiryDateTime; }
    public void setExpiryDateTime(String expiryDateTime) { this.expiryDateTime = expiryDateTime; }

    public Double getStockQty() { return stockQty; }
    public void setStockQty(Double stockQty) { this.stockQty = stockQty; }
    public void setStockQty(double stockQty) { this.stockQty = stockQty; }

    public Double getNumberOfProduct() { return numberOfProduct; }
    public void setNumberOfProduct(Double numberOfProduct) { this.numberOfProduct = numberOfProduct; }
    public void setNumberOfProduct(double numberOfProduct) { this.numberOfProduct = numberOfProduct; }

    public String getProductCode() { return productCode; }
    public void setProductCode(String productCode) { this.productCode = productCode; }
}