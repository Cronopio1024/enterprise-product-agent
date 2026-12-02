package com.example.productagent.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "products")
public class ProductEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_code", nullable = false, unique = true, length = 32)
    private String productCode;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "annual_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal annualPrice;

    @Column(nullable = false, length = 8)
    private String currency;

    @Column(name = "available_units", nullable = false)
    private int availableUnits;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ProductEntity() {
    }

    public ProductEntity(
            String productCode,
            String name,
            BigDecimal annualPrice,
            String currency,
            int availableUnits,
            boolean active,
            Instant updatedAt) {
        this.productCode = productCode;
        this.name = name;
        this.annualPrice = annualPrice;
        this.currency = currency;
        this.availableUnits = availableUnits;
        this.active = active;
        this.updatedAt = updatedAt;
    }

    public String getProductCode() {
        return productCode;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getAnnualPrice() {
        return annualPrice;
    }

    public String getCurrency() {
        return currency;
    }

    public int getAvailableUnits() {
        return availableUnits;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
