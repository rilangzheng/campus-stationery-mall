package com.campus.stationery.cart.dto;
import jakarta.validation.constraints.*;
public record QuantityRequest(@NotNull @Min(1) @Max(99) Integer quantity) {}
