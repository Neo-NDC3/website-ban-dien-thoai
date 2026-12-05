package com.phonestore.catalog.repository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import com.phonestore.catalog.model.Product;
import com.phonestore.catalog.model.ProductType;
import com.phonestore.catalog.model.ProductVariant;

import jakarta.persistence.criteria.Predicate;

public final class ProductSpecifications {

    private ProductSpecifications() {
    }

    public static Specification<Product> search(
            String keyword,
            Long brandId,
            Long categoryId,
            ProductType productType,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            String sort) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(builder.isTrue(root.get("active")));
            var brand = root.join("brand");
            var category = root.join("category");
            predicates.add(builder.isTrue(brand.get("active")));
            predicates.add(builder.isTrue(category.get("active")));

            var activeVariantsQuery = query.subquery(Long.class);
            var activeVariant = activeVariantsQuery.from(ProductVariant.class);
            activeVariantsQuery.select(activeVariant.get("product").get("id"))
                    .where(
                            builder.equal(activeVariant.get("product").get("id"), root.get("id")),
                            builder.isTrue(activeVariant.get("active")));
            predicates.add(builder.exists(activeVariantsQuery));

            if (keyword != null && !keyword.isBlank()) {
                String pattern = "%" + keyword.trim().toLowerCase() + "%";
                predicates.add(builder.or(
                        builder.like(builder.lower(root.get("name")), pattern),
                        builder.like(builder.lower(root.get("model")), pattern),
                        builder.like(builder.lower(brand.get("name")), pattern)));
            }

            if (brandId != null) {
                predicates.add(builder.equal(brand.get("id"), brandId));
            }
            if (categoryId != null) {
                predicates.add(builder.equal(category.get("id"), categoryId));
            }
            if (productType != null) {
                predicates.add(builder.equal(root.get("productType"), productType));
            }

            if (minPrice != null || maxPrice != null) {
                var variantQuery = query.subquery(Long.class);
                var variant = variantQuery.from(ProductVariant.class);
                List<Predicate> variantPredicates = new ArrayList<>();
                variantPredicates.add(builder.equal(variant.get("product").get("id"), root.get("id")));
                variantPredicates.add(builder.isTrue(variant.get("active")));
                if (minPrice != null) {
                    variantPredicates.add(builder.greaterThanOrEqualTo(variant.get("price"), minPrice));
                }
                if (maxPrice != null) {
                    variantPredicates.add(builder.lessThanOrEqualTo(variant.get("price"), maxPrice));
                }
                variantQuery.select(variant.get("product").get("id"))
                        .where(variantPredicates.toArray(Predicate[]::new));
                predicates.add(builder.exists(variantQuery));
            }

            if (query.getResultType() != Long.class) {
                query.orderBy(switch (sort) {
                    case "newest" -> builder.desc(root.get("createdAt"));
                    case "price-asc", "price-desc" -> {
                        var priceQuery = query.subquery(BigDecimal.class);
                        var variant = priceQuery.from(ProductVariant.class);
                        List<Predicate> pricePredicates = new ArrayList<>();
                        pricePredicates.add(
                                builder.equal(variant.get("product").get("id"), root.get("id")));
                        pricePredicates.add(builder.isTrue(variant.get("active")));
                        if (minPrice != null) {
                            pricePredicates.add(
                                    builder.greaterThanOrEqualTo(variant.get("price"), minPrice));
                        }
                        if (maxPrice != null) {
                            pricePredicates.add(
                                    builder.lessThanOrEqualTo(variant.get("price"), maxPrice));
                        }
                        priceQuery.select(builder.min(variant.<BigDecimal>get("price")))
                                .where(pricePredicates.toArray(Predicate[]::new));
                        yield sort.equals("price-asc")
                                ? builder.asc(priceQuery)
                                : builder.desc(priceQuery);
                    }
                    case "name-asc" -> builder.asc(root.get("name"));
                    default -> throw new IllegalArgumentException("Unsupported sort option: " + sort);
                });
            }

            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }
}
