package com.campus.stationery.cart.mapper;
import com.campus.stationery.cart.model.CartRow;
import com.campus.stationery.catalog.model.Product;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.*;
@Mapper
public interface CartMapper {
    Long lockUser(long userId);
    Product lockProduct(long productId);
    List<CartRow> list(long userId);
    CartRow findById(@Param("userId") long userId,@Param("id") long id);
    CartRow findByProduct(@Param("userId") long userId,@Param("productId") long productId);
    void insert(@Param("userId") long userId,@Param("productId") long productId,@Param("quantity") int quantity,@Param("now") LocalDateTime now);
    int update(@Param("userId") long userId,@Param("id") long id,@Param("quantity") int quantity,@Param("now") LocalDateTime now);
    int delete(@Param("userId") long userId,@Param("id") long id);
}
