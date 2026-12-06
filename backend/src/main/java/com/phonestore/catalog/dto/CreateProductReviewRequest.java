package com.phonestore.catalog.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateProductReviewRequest(
        @Min(value = 1, message = "Số sao tối thiểu là 1")
        @Max(value = 5, message = "Số sao tối đa là 5")
        int rating,
        @NotBlank(message = "Vui lòng nhập nội dung bình luận")
        @Size(max = 1000, message = "Bình luận tối đa 1000 ký tự")
        String comment) {
}
