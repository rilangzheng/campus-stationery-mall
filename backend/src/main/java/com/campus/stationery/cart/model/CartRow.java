package com.campus.stationery.cart.model;
import com.campus.stationery.catalog.model.Product;
import java.time.LocalDateTime;
public class CartRow {
    private Long id; private Integer quantity; private LocalDateTime updatedAt; private Product product;
    public Long getId() {return id;} public void setId(Long id) {this.id=id;}
    public Integer getQuantity() {return quantity;} public void setQuantity(Integer quantity) {this.quantity=quantity;}
    public LocalDateTime getUpdatedAt() {return updatedAt;} public void setUpdatedAt(LocalDateTime updatedAt) {this.updatedAt=updatedAt;}
    public Product getProduct() {return product;} public void setProduct(Product product) {this.product=product;}
}
