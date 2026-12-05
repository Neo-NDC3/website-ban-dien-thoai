package com.phonestore.inventory.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.phonestore.inventory.model.PurchaseReceipt;

public interface PurchaseReceiptRepository extends JpaRepository<PurchaseReceipt, Long> {

    @EntityGraph(attributePaths = {"receivedByEmployee", "items", "items.variant"})
    List<PurchaseReceipt> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"receivedByEmployee", "items", "items.variant"})
    Optional<PurchaseReceipt> findWithDetailsById(Long id);
}
