package com.campus.stationery.order;

import com.campus.stationery.cart.service.CartService;
import com.campus.stationery.order.dto.CreateOrderRequest;
import com.campus.stationery.order.service.OrderService;
import com.campus.stationery.common.exception.BusinessException;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import static org.junit.jupiter.api.Assertions.*;

// AI辅助：独立线程、连接、事务竞争真实MySQL最后一件库存与幂等键。
@SpringBootTest @ActiveProfiles("test")
class OrderConcurrencyTest {
    @Autowired OrderService orders; @Autowired CartService carts; @Autowired JdbcTemplate jdbc;
    @Test void twoCustomersCannotOversellLastUnit() throws Exception {race(false);}
    @Test void sameRequestCreatesExactlyOneOrder() throws Exception {race(true);}
    @Test void databaseFailureAfterFirstLineRollsBackOrderStockAndCart() {
        String name="ord_"+UUID.randomUUID().toString().substring(0,8);
        jdbc.update("INSERT INTO app_user(username,email,password_hash,role,created_at,updated_at) VALUES(?,?,'test-hash','CUSTOMER',NOW(3),NOW(3))",name,name+"@example.com");
        long id=jdbc.queryForObject("SELECT id FROM app_user WHERE username=?",Long.class,name);
        String trigger="order_fail_"+UUID.randomUUID().toString().replace("-","").substring(0,12);
        int stock101=jdbc.queryForObject("SELECT stock FROM product WHERE id=101",Integer.class);
        int stock105=jdbc.queryForObject("SELECT stock FROM product WHERE id=105",Integer.class);
        try {
            carts.add(id,101,1);carts.add(id,105,2);
            // 测试库临时触发器：第一项已经写入/扣库存/清购物车后，第二项写入故意失败。
            jdbc.execute("CREATE TRIGGER "+trigger+" BEFORE INSERT ON order_item FOR EACH ROW BEGIN IF NEW.product_id=105 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='order rollback test'; END IF; END");
            var request=new CreateOrderRequest(UUID.randomUUID().toString(),List.of(new CreateOrderRequest.Item("101",1),new CreateOrderRequest.Item("105",2)),new CreateOrderRequest.Receiver("回滚演示","00000000000","校园A栋"));
            assertThrows(org.springframework.dao.DataAccessException.class,()->orders.createOrder(id,request));
            assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM orders WHERE user_id=?",Integer.class,id));
            assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM cart_item WHERE user_id=?",Integer.class,id));
            assertEquals(stock101,jdbc.queryForObject("SELECT stock FROM product WHERE id=101",Integer.class));
            assertEquals(stock105,jdbc.queryForObject("SELECT stock FROM product WHERE id=105",Integer.class));
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS "+trigger);
            jdbc.update("DELETE FROM order_item WHERE order_id IN (SELECT id FROM orders WHERE user_id=?)",id);
            jdbc.update("DELETE FROM orders WHERE user_id=?",id);jdbc.update("DELETE FROM cart_item WHERE user_id=?",id);jdbc.update("DELETE FROM app_user WHERE id=?",id);
        }
    }
    void race(boolean sameRequest) throws Exception {
        List<Long> users=new ArrayList<>();var pool=Executors.newFixedThreadPool(2);var start=new CountDownLatch(1);
        int stock=jdbc.queryForObject("SELECT stock FROM product WHERE id=114",Integer.class);
        try {
            for(int i=0;i<(sameRequest?1:2);i++) {
                String name="ord_"+UUID.randomUUID().toString().substring(0,8);
                jdbc.update("INSERT INTO app_user(username,email,password_hash,role,created_at,updated_at) VALUES(?,?,'test-hash','CUSTOMER',NOW(3),NOW(3))",name,name+"@example.com");
                long id=jdbc.queryForObject("SELECT id FROM app_user WHERE username=?",Long.class,name);users.add(id);carts.add(id,114,1);
            }
            String key=UUID.randomUUID().toString();var jobs=new ArrayList<Future<String>>();
            for(int i=0;i<2;i++) {
                long id=users.get(sameRequest?0:i);
                jobs.add(pool.submit(()->{
                    assertTrue(start.await(10,TimeUnit.SECONDS));
                    var request=new CreateOrderRequest(key,List.of(new CreateOrderRequest.Item("114",1)),new CreateOrderRequest.Receiver("并发演示","00000000000","校园A栋"));
                    try {return orders.createOrder(id,request).created()?"created":"reused";}
                    catch(BusinessException ex) {return ex.getCode();}
                }));
            }
            assertEquals(1,stock,"该演示商品应有最后一件库存");start.countDown();var outcomes=new ArrayList<String>();
            for(var job:jobs) outcomes.add(job.get(20,TimeUnit.SECONDS));
            assertEquals(1,Collections.frequency(outcomes,"created"));
            assertEquals(1,Collections.frequency(outcomes,sameRequest?"reused":"INSUFFICIENT_STOCK"));
            assertEquals(0,jdbc.queryForObject("SELECT stock FROM product WHERE id=114",Integer.class));
            int count=0,cartCount=0;
            for(long id:users) {count+=jdbc.queryForObject("SELECT COUNT(*) FROM orders WHERE user_id=?",Integer.class,id);cartCount+=jdbc.queryForObject("SELECT COUNT(*) FROM cart_item WHERE user_id=?",Integer.class,id);}
            assertEquals(1,count);assertEquals(sameRequest?0:1,cartCount);
        } finally {
            pool.shutdownNow();assertTrue(pool.awaitTermination(20,TimeUnit.SECONDS));
            for(long id:users) {
                jdbc.update("DELETE FROM order_item WHERE order_id IN (SELECT id FROM orders WHERE user_id=?)",id);
                jdbc.update("DELETE FROM orders WHERE user_id=?",id);jdbc.update("DELETE FROM cart_item WHERE user_id=?",id);jdbc.update("DELETE FROM app_user WHERE id=?",id);
            }
            jdbc.update("UPDATE product SET stock=? WHERE id=114",stock);
        }
    }
}
