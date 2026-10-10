package com.campus.stationery.catalog;
import com.campus.stationery.catalog.dto.ProductWrite;
import com.campus.stationery.catalog.service.AdminProductService;
import com.campus.stationery.order.service.OrderService;
import com.campus.stationery.order.dto.CreateOrderRequest;
import com.campus.stationery.cart.service.CartService;
import com.campus.stationery.common.exception.BusinessException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import static org.junit.jupiter.api.Assertions.*;

// 独立事务竞争真实商品锁；只清理本测试生成的账号、商品和订单。
@SpringBootTest @ActiveProfiles("test")
class AdminProductOrderTest {
    @Autowired AdminProductService products;@Autowired OrderService orders;@Autowired CartService carts;
    @Autowired JdbcTemplate jdbc;@Autowired ObjectMapper json;
    ProductWrite body(String value,boolean creating) throws Exception {var body=json.readValue(value,ProductWrite.class);body.validate(creating);return body;}
    long product() throws Exception {return Long.parseLong(products.create(body("{\"categoryId\":\"1\",\"name\":\"库存事务实验商品\",\"specification\":\"单件\",\"price\":\"8.50\",\"stock\":30,\"status\":\"ON_SALE\"}",true)).id());}
    long user(){String name="prod_"+UUID.randomUUID().toString().substring(0,8);jdbc.update("INSERT INTO app_user(username,email,password_hash,role,created_at,updated_at) VALUES(?,?,'test-hash','CUSTOMER',NOW(3),NOW(3))",name,name+"@example.com");return jdbc.queryForObject("SELECT id FROM app_user WHERE username=?",Long.class,name);}
    CreateOrderRequest request(long product){return new CreateOrderRequest(UUID.randomUUID().toString(),List.of(new CreateOrderRequest.Item(Long.toString(product),2)),new CreateOrderRequest.Receiver("演示","00000000000","校园A栋"));}
    void cleanup(long user,long product){jdbc.update("DELETE FROM order_item WHERE order_id IN(SELECT id FROM orders WHERE user_id=?)",user);jdbc.update("DELETE FROM orders WHERE user_id=?",user);jdbc.update("DELETE FROM cart_item WHERE user_id=?",user);jdbc.update("DELETE FROM app_user WHERE id=?",user);jdbc.update("DELETE FROM product WHERE id=?",product);}
    @Test void metadataAndPriceChangesPreserveOrderSnapshotAndInventory() throws Exception {
        long product=product(),user=user();try{
            carts.add(user,product,2);var created=orders.createOrder(user,request(product)).order();long id=Long.parseLong(created.id());
            products.update(product,body("{\"name\":\"新名称\",\"price\":\"9.99\",\"status\":\"OFF_SALE\"}",false));
            assertEquals(28,products.detail(product).stock());
            var detail=orders.detail(user,id);assertEquals("17.00",detail.totalAmount());
            assertEquals("库存事务实验商品",jdbc.queryForObject("SELECT product_name FROM order_item WHERE order_id=?",String.class,id));
            assertEquals("8.50",jdbc.queryForObject("SELECT CAST(unit_price AS CHAR) FROM order_item WHERE order_id=?",String.class,id));
            orders.cancel(user,id);assertEquals(30,products.detail(product).stock());
        }finally{cleanup(user,product);}
    }
    @Test void orderAndAdminStockUpdateSerializeWithoutLostDeduction() throws Exception {
        long product=product(),user=user();var pool=Executors.newFixedThreadPool(2);var start=new CountDownLatch(1);
        try{
            carts.add(user,product,2);var request=request(product);var update=body("{\"stock\":40,\"expectedStock\":30}",false);
            var orderJob=pool.submit(()->{assertTrue(start.await(10,TimeUnit.SECONDS));return orders.createOrder(user,request).order();});
            var adminJob=pool.submit(()->{assertTrue(start.await(10,TimeUnit.SECONDS));try{products.update(product,update);return "UPDATED";}catch(BusinessException ex){return ex.getCode();}});
            start.countDown();var order=orderJob.get(20,TimeUnit.SECONDS);String result=adminJob.get(20,TimeUnit.SECONDS);
            assertTrue(Set.of("UPDATED","STOCK_CHANGED").contains(result));assertEquals(result.equals("UPDATED")?38:28,products.detail(product).stock());
            orders.cancel(user,Long.parseLong(order.id()));assertEquals(result.equals("UPDATED")?40:30,products.detail(product).stock());
        }finally{pool.shutdownNow();assertTrue(pool.awaitTermination(20,TimeUnit.SECONDS));cleanup(user,product);}
    }
}
