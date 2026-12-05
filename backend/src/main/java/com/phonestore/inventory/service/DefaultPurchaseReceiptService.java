package com.phonestore.inventory.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.phonestore.auth.model.UserRole;
import com.phonestore.auth.repository.AccountUserRepository;
import com.phonestore.catalog.model.ProductVariant;
import com.phonestore.catalog.repository.ProductVariantRepository;
import com.phonestore.inventory.dto.CreatePurchaseReceiptItemRequest;
import com.phonestore.inventory.dto.CreatePurchaseReceiptRequest;
import com.phonestore.inventory.dto.PurchaseReceiptItemResponse;
import com.phonestore.inventory.dto.PurchaseReceiptResponse;
import com.phonestore.inventory.model.PurchaseReceipt;
import com.phonestore.inventory.model.PurchaseReceiptItem;
import com.phonestore.inventory.model.ReceiptStatus;
import com.phonestore.inventory.repository.PurchaseReceiptRepository;

@Service
@Transactional(readOnly = true)
public class DefaultPurchaseReceiptService implements PurchaseReceiptService {

    private final AccountUserRepository accountUserRepository;
    private final ProductVariantRepository variantRepository;
    private final PurchaseReceiptRepository receiptRepository;

    public DefaultPurchaseReceiptService(
            AccountUserRepository accountUserRepository,
            ProductVariantRepository variantRepository,
            PurchaseReceiptRepository receiptRepository) {
        this.accountUserRepository = accountUserRepository;
        this.variantRepository = variantRepository;
        this.receiptRepository = receiptRepository;
    }

    @Override
    public List<PurchaseReceiptResponse> getReceipts() {
        return receiptRepository.findAllByOrderByCreatedAtDesc().stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public PurchaseReceiptResponse createDraft(String employeeEmail, CreatePurchaseReceiptRequest request) {
        Set<Long> variantIds = new HashSet<>();
        for (CreatePurchaseReceiptItemRequest item : request.items()) {
            if (!variantIds.add(item.variantId())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Each product variant may only appear once per receipt");
            }
        }

        var employee = accountUserRepository.findByEmailIgnoreCase(employeeEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Employee account not found"));
        if (employee.getRole() != UserRole.EMPLOYEE && employee.getRole() != UserRole.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Employee role is required");
        }
        List<ProductVariant> variants = variantRepository.findAllById(variantIds);
        if (variants.size() != variantIds.size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "One or more product variants were not found");
        }
        Map<Long, ProductVariant> variantsById = new HashMap<>();
        variants.forEach(variant -> variantsById.put(variant.getId(), variant));

        BigDecimal total = BigDecimal.ZERO;
        for (CreatePurchaseReceiptItemRequest item : request.items()) {
            total = total.add(item.unitCost().multiply(BigDecimal.valueOf(item.quantity())));
        }

        PurchaseReceipt receipt = new PurchaseReceipt(employee, total);
        for (CreatePurchaseReceiptItemRequest item : request.items()) {
            ProductVariant variant = variantsById.get(item.variantId());
            receipt.addItem(new PurchaseReceiptItem(
                    variant,
                    variant.getProduct().getName(),
                    variant.getSku(),
                    variant.getColor(),
                    variant.getStorage(),
                    item.quantity(),
                    item.unitCost()));
        }

        return toResponse(receiptRepository.save(receipt));
    }

    @Override
    @Transactional
    public PurchaseReceiptResponse receive(Long receiptId) {
        PurchaseReceipt receipt = findReceipt(receiptId);
        if (receipt.getStatus() != ReceiptStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only draft receipts can be received");
        }
        List<Long> variantIds = receipt.getItems().stream()
                .map(item -> item.getVariant().getId())
                .distinct()
                .toList();
        Map<Long, ProductVariant> lockedVariants = new HashMap<>();
        variantRepository.findAllForUpdate(variantIds)
                .forEach(variant -> lockedVariants.put(variant.getId(), variant));
        if (lockedVariants.size() != variantIds.size()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Unable to update inventory for this receipt");
        }
        receipt.getItems().forEach(item ->
                lockedVariants.get(item.getVariant().getId()).increaseStock(item.getQuantity()));
        if (!receipt.receive(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only draft receipts can be received");
        }
        return toResponse(receipt);
    }

    @Override
    @Transactional
    public PurchaseReceiptResponse cancelDraft(Long receiptId) {
        PurchaseReceipt receipt = findReceipt(receiptId);
        if (!receipt.cancel()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only draft receipts can be cancelled");
        }
        return toResponse(receipt);
    }

    private PurchaseReceipt findReceipt(Long id) {
        return receiptRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Purchase receipt not found"));
    }

    private PurchaseReceiptResponse toResponse(PurchaseReceipt receipt) {
        List<PurchaseReceiptItemResponse> items = receipt.getItems().stream()
                .map(item -> new PurchaseReceiptItemResponse(
                        item.getVariant().getId(),
                        item.getProductName(),
                        item.getSku(),
                        item.getColor(),
                        item.getStorage(),
                        item.getQuantity(),
                        item.getUnitCost(),
                        item.getUnitCost().multiply(BigDecimal.valueOf(item.getQuantity()))))
                .toList();
        return new PurchaseReceiptResponse(
                receipt.getId(),
                receipt.getReceiptNumber(),
                receipt.getReceivedByEmployee().getId(),
                receipt.getReceivedByEmployee().getFullName(),
                receipt.getStatus(),
                receipt.getTotalAmount(),
                receipt.getCreatedAt(),
                receipt.getReceivedAt(),
                items);
    }
}
