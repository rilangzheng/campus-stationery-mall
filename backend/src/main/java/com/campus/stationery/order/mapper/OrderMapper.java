package com.campus.stationery.order.mapper;

import com.campus.stationery.order.model.*;
import com.campus.stationery.catalog.model.Product;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface OrderMapper {
    String lockUserEmail(long userId);
    OrderRow lockByKey(@Param("userId") long userId,@Param("key") String key);
    OrderRow findOwn(@Param("userId") long userId,@Param("id") long id);
    Product lockProduct(long productId);
    Integer lockCartQuantity(@Param("userId") long userId,@Param("productId") long productId);
    void insert(OrderRow order);
    void insertItem(OrderItemRow item);
    List<OrderItemRow> items(long orderId);
    int deductStock(@Param("productId") long productId,@Param("quantity") int quantity,@Param("now") LocalDateTime now);
    int deleteCart(@Param("userId") long userId,@Param("productId") long productId);
}
