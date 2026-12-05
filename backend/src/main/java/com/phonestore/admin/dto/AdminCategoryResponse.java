package com.phonestore.admin.dto;

public record AdminCategoryResponse(Long id, String name, String slug, String description, boolean active) {
}
