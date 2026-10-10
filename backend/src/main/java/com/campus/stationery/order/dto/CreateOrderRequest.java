package com.campus.stationery.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

public record CreateOrderRequest(
        @NotBlank @Pattern(regexp="[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}") String requestKey,
        @NotEmpty @Size(max=20) List<@NotNull @Valid Item> items,
        @NotNull @Valid Receiver receiver) {
    public record Item(@NotBlank String productId,@NotNull @Min(1) @Max(99) Integer quantity) {}
    public record Receiver(@NotBlank @Size(max=30) String name,
                           @NotBlank @Pattern(regexp="[0-9]{11}") String phone,
                           @NotBlank @Size(max=200) String address) {
        public Receiver {name=trim(name);phone=trim(phone);address=trim(address);}
        private static String trim(String text) {return text==null?null:text.strip();}
    }
}
