package com.phonestore.inventory.service;

import java.util.List;

import com.phonestore.inventory.dto.CreatePurchaseReceiptRequest;
import com.phonestore.inventory.dto.PurchaseReceiptResponse;

public interface PurchaseReceiptService {

    List<PurchaseReceiptResponse> getReceipts();

    PurchaseReceiptResponse createDraft(String employeeEmail, CreatePurchaseReceiptRequest request);

    PurchaseReceiptResponse receive(Long receiptId);

    PurchaseReceiptResponse cancelDraft(Long receiptId);
}
