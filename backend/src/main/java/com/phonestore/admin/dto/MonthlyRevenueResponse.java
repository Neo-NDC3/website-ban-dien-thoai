package com.phonestore.admin.dto;

import java.math.BigDecimal;

public record MonthlyRevenueResponse(int month, BigDecimal revenue, long orderCount) {
}
