package com.campus.stationery.statistics;
import com.campus.stationery.order.dto.AdminOrderQuery;
import java.math.BigDecimal;
import java.util.List;
import org.apache.ibatis.annotations.*;
@Mapper
public interface StatisticsMapper {
 record Total(long paidOrderCount,BigDecimal salesAmount){}
 record Row(long productId,String productName,String specification,long quantity,BigDecimal salesAmount){}
 @Select("SELECT COUNT(*) paid_order_count,COALESCE(SUM(total_amount),0) sales_amount FROM orders WHERE status IN('PAID','SHIPPED','COMPLETED') AND paid_at>=#{start} AND paid_at<#{end}") Total total(AdminOrderQuery query);
 @Select("SELECT p.id product_id,p.name product_name,p.specification,SUM(i.quantity) quantity,SUM(i.line_total) sales_amount FROM orders o JOIN order_item i ON i.order_id=o.id JOIN product p ON p.id=i.product_id WHERE o.status IN('PAID','SHIPPED','COMPLETED') AND o.paid_at>=#{start} AND o.paid_at<#{end} GROUP BY p.id,p.name,p.specification ORDER BY quantity DESC,p.id ASC LIMIT 10") List<Row> ranking(AdminOrderQuery query);
}
