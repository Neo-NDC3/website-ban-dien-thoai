package com.phonestore.admin.dto;

import java.math.BigDecimal;
import java.util.List;

public record RevenueReportResponse(
        int year,
        BigDecimal totalRevenue,
        long totalOrders,
        List<MonthlyRevenueResponse> months) {
}
