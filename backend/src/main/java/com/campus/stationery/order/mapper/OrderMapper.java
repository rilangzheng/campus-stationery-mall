package com.campus.stationery.order.mapper;

import com.campus.stationery.order.model.*;
import com.campus.stationery.catalog.model.Product;
import com.campus.stationery.order.dto.OrderQuery;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface OrderMapper {
    String lockUserEmail(long userId);
    OrderRow findAdmin(long id);
    OrderRow lockAdmin(long id);
    long countAdmin(com.campus.stationery.order.dto.AdminOrderQuery query);
    List<OrderRow> listAdmin(com.campus.stationery.order.dto.AdminOrderQuery query);
    com.campus.stationery.auth.model.UserAccount customer(long userId);
    NotificationRow notification(long orderId);
    int markShipped(@Param("id") long id,@Param("now") LocalDateTime now);
    int insertShipment(@Param("order") OrderRow order,@Param("now") LocalDateTime now,@Param("body") String body);
    OrderRow lockByKey(@Param("userId") long userId,@Param("key") String key);
    OrderRow findOwn(@Param("userId") long userId,@Param("id") long id);
    OrderRow lockOwn(@Param("userId") long userId,@Param("id") long id);
    long countOwn(@Param("userId") long userId,@Param("query") OrderQuery query);
    List<OrderRow> listOwn(@Param("userId") long userId,@Param("query") OrderQuery query);
    int markPaid(@Param("id") long id,@Param("now") LocalDateTime now);
    int markCancelled(@Param("id") long id,@Param("now") LocalDateTime now);
    int markCompleted(@Param("id") long id,@Param("now") LocalDateTime now);
    int restoreStock(@Param("productId") long productId,@Param("quantity") int quantity,@Param("now") LocalDateTime now);
    Product lockProduct(long productId);
    Integer lockCartQuantity(@Param("userId") long userId,@Param("productId") long productId);
    void insert(OrderRow order);
    void insertItem(OrderItemRow item);
    List<OrderItemRow> items(long orderId);
    int deductStock(@Param("productId") long productId,@Param("quantity") int quantity,@Param("now") LocalDateTime now);
    int deleteCart(@Param("userId") long userId,@Param("productId") long productId);
}
