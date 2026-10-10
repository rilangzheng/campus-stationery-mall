package com.campus.stationery.order;
import com.campus.stationery.order.service.OrderService;
import com.campus.stationery.order.dto.CreateOrderRequest;
import com.campus.stationery.cart.service.CartService;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest @ActiveProfiles("test")
class AdminShipmentTransactionTest {
    @Autowired OrderService orders; @Autowired CartService carts; @Autowired JdbcTemplate jdbc;
    long user(){String name="ship_"+UUID.randomUUID().toString().substring(0,8);jdbc.update("INSERT INTO app_user(username,email,password_hash,role,created_at,updated_at) VALUES(?,?,'test-hash','CUSTOMER',NOW(3),NOW(3))",name,name+"@example.com");return jdbc.queryForObject("SELECT id FROM app_user WHERE username=?",Long.class,name);}
    long paid(long user){carts.add(user,105,2);long id=Long.parseLong(orders.createOrder(user,new CreateOrderRequest(UUID.randomUUID().toString(),List.of(new CreateOrderRequest.Item("105",2)),new CreateOrderRequest.Receiver("演示","00000000000","校园A栋"))).order().id());orders.mockPayment(user,id);return id;}
    void cleanup(long user){jdbc.update("DELETE FROM email_notification WHERE order_id IN(SELECT id FROM orders WHERE user_id=?)",user);jdbc.update("DELETE FROM order_item WHERE order_id IN(SELECT id FROM orders WHERE user_id=?)",user);jdbc.update("DELETE FROM orders WHERE user_id=?",user);jdbc.update("DELETE FROM cart_item WHERE user_id=?",user);jdbc.update("DELETE FROM app_user WHERE id=?",user);jdbc.update("UPDATE product SET stock=30 WHERE id=105");}
    @Test void concurrentShipmentCreatesExactlyOneTask() throws Exception {
        long user=user();var pool=Executors.newFixedThreadPool(4);var start=new CountDownLatch(1);
        try{long id=paid(user);var jobs=new ArrayList<Future<String>>();for(int i=0;i<8;i++)jobs.add(pool.submit(()->{assertTrue(start.await(10,TimeUnit.SECONDS));return orders.ship(id).order().status();}));start.countDown();for(var job:jobs)assertEquals("SHIPPED",job.get(20,TimeUnit.SECONDS));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM email_notification WHERE order_id=?",Integer.class,id));assertEquals(28,jdbc.queryForObject("SELECT stock FROM product WHERE id=105",Integer.class));}
        finally{pool.shutdownNow();assertTrue(pool.awaitTermination(20,TimeUnit.SECONDS));cleanup(user);}
    }
    @Test void notificationInsertFailureRollsBackShipment(){
        long user=user();try{long id=paid(user);jdbc.update("INSERT INTO email_notification(order_id,recipient,subject,body,next_attempt_at,created_at,updated_at) VALUES(?,'test@example.com','冲突夹具','仅事务验证',NOW(3),NOW(3),NOW(3))",id);
            assertThrows(org.springframework.dao.DuplicateKeyException.class,()->orders.ship(id));assertEquals("PAID",jdbc.queryForObject("SELECT status FROM orders WHERE id=?",String.class,id));assertNull(jdbc.queryForObject("SELECT shipped_at FROM orders WHERE id=?",java.sql.Timestamp.class,id));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM email_notification WHERE order_id=?",Integer.class,id));
        }finally{cleanup(user);}
    }
}
