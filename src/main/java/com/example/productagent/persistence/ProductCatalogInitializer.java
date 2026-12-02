package com.example.productagent.persistence;

import com.example.productagent.persistence.entity.ProductEntity;
import com.example.productagent.persistence.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Component
public class ProductCatalogInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ProductCatalogInitializer.class);

    private final ProductRepository productRepository;

    public ProductCatalogInitializer(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        Instant now = Instant.now();
        seedIfMissing(new ProductEntity(
                "ZH-START",
                "启航版",
                new BigDecimal("9800.00"),
                "CNY",
                30,
                true,
                now));
        seedIfMissing(new ProductEntity(
                "ZH-TEAM",
                "团队版",
                new BigDecimal("29800.00"),
                "CNY",
                12,
                true,
                now));
        seedIfMissing(new ProductEntity(
                "ZH-ENTERPRISE",
                "企业版",
                new BigDecimal("98000.00"),
                "CNY",
                5,
                true,
                now));
    }

    private void seedIfMissing(ProductEntity product) {
        if (productRepository.findByProductCode(product.getProductCode()).isEmpty()) {
            productRepository.save(product);
            log.info("已初始化演示产品: {}", product.getProductCode());
        }
    }
}
