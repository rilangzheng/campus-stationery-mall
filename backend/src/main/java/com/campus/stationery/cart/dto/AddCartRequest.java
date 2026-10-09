package com.campus.stationery.cart.dto;
import jakarta.validation.constraints.*;
public record AddCartRequest(@NotNull @Pattern(regexp="[0-9]{1,19}") String productId,
                             @NotNull @Min(1) @Max(99) Integer quantity) {}
