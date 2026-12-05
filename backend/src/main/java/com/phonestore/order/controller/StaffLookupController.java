package com.phonestore.order.controller;

import java.util.List;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.phonestore.order.dto.StaffCustomerResponse;
import com.phonestore.order.dto.StaffVariantResponse;
import com.phonestore.order.service.StaffLookupService;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Validated
@RestController
@RequestMapping("/api/staff")
public class StaffLookupController {

    private final StaffLookupService staffLookupService;

    public StaffLookupController(StaffLookupService staffLookupService) {
        this.staffLookupService = staffLookupService;
    }

    @GetMapping("/variants")
    public List<StaffVariantResponse> getActiveVariants() {
        return staffLookupService.getActiveVariants();
    }

    @GetMapping("/customers")
    public List<StaffCustomerResponse> searchCustomers(
            @RequestParam @NotBlank @Size(min = 2, max = 254) String query) {
        return staffLookupService.searchCustomers(query);
    }
}
