package com.phonestore.inventory.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

public record CreatePurchaseReceiptRequest(
        @NotEmpty @Size(max = 100) List<@Valid CreatePurchaseReceiptItemRequest> items) {
}
