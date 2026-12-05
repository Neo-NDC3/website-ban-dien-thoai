package com.phonestore.inventory.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.phonestore.inventory.dto.CreatePurchaseReceiptRequest;
import com.phonestore.inventory.dto.PurchaseReceiptResponse;
import com.phonestore.inventory.service.PurchaseReceiptService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/staff")
public class StaffInventoryController {

    private final PurchaseReceiptService purchaseReceiptService;

    public StaffInventoryController(PurchaseReceiptService purchaseReceiptService) {
        this.purchaseReceiptService = purchaseReceiptService;
    }

    @GetMapping("/purchase-receipts")
    public List<PurchaseReceiptResponse> getReceipts() {
        return purchaseReceiptService.getReceipts();
    }

    @PostMapping("/purchase-receipts")
    public ResponseEntity<PurchaseReceiptResponse> createDraft(
            @AuthenticationPrincipal UserDetails employee,
            @Valid @RequestBody CreatePurchaseReceiptRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(purchaseReceiptService.createDraft(employee.getUsername(), request));
    }

    @PatchMapping("/purchase-receipts/{id}/receive")
    public PurchaseReceiptResponse receive(@PathVariable Long id) {
        return purchaseReceiptService.receive(id);
    }

    @PatchMapping("/purchase-receipts/{id}/cancel")
    public PurchaseReceiptResponse cancelDraft(@PathVariable Long id) {
        return purchaseReceiptService.cancelDraft(id);
    }
}
