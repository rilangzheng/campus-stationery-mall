package com.campus.stationery.order;
import com.campus.stationery.order.service.OrderService;
import com.campus.stationery.order.dto.CreateOrderRequest;
import com.campus.stationery.cart.service.CartService;
import com.campus.stationery.common.exception.BusinessException;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import static org.junit.jupiter.api.Assertions.*;

// AI辅助：真实独立事务验证同订单锁的竞争、取消幂等及部分恢复失败回滚。
@SpringBootTest @ActiveProfiles("test")
class OrderLifecycleConcurrencyTest {
    @Autowired OrderService orders;@Autowired CartService carts;@Autowired JdbcTemplate jdbc;
    long user(){String name="life_"+UUID.randomUUID().toString().substring(0,8);jdbc.update("INSERT INTO app_user(username,email,password_hash,role,created_at,updated_at) VALUES(?,?,'test-hash','CUSTOMER',NOW(3),NOW(3))",name,name+"@example.com");return jdbc.queryForObject("SELECT id FROM app_user WHERE username=?",Long.class,name);}
    long create(long user,boolean two){
        carts.add(user,105,2);var lines=new ArrayList<CreateOrderRequest.Item>();lines.add(new CreateOrderRequest.Item("105",2));
        if(two){carts.add(user,101,1);lines.add(new CreateOrderRequest.Item("101",1));}
        return Long.parseLong(orders.createOrder(user,new CreateOrderRequest(UUID.randomUUID().toString(),lines,new CreateOrderRequest.Receiver("演示","00000000000","校园A栋"))).order().id());
    }
    void cleanup(long user){jdbc.update("DELETE FROM order_item WHERE order_id IN(SELECT id FROM orders WHERE user_id=?)",user);jdbc.update("DELETE FROM orders WHERE user_id=?",user);jdbc.update("DELETE FROM cart_item WHERE user_id=?",user);jdbc.update("DELETE FROM app_user WHERE id=?",user);jdbc.update("UPDATE product SET stock=30 WHERE id=105");jdbc.update("UPDATE product SET stock=120 WHERE id=101");}
    @Test void paymentAndCancellationHaveOnlyOneWinner() throws Exception {race(true);}
    @Test void concurrentRepeatedCancellationRestoresOnlyOnce() throws Exception {race(false);}
    void race(boolean mixed) throws Exception {
        long user=user();var pool=Executors.newFixedThreadPool(4);var start=new CountDownLatch(1);
        try{
            long id=create(user,false);var jobs=new ArrayList<Future<String>>();
            for(int i=0;i<(mixed?2:10);i++){boolean pay=mixed&&i==0;jobs.add(pool.submit(()->{
                assertTrue(start.await(10,TimeUnit.SECONDS));
                try{return (pay?orders.mockPayment(user,id):orders.cancel(user,id)).status();}
                catch(BusinessException ex){return ex.getCode();}
            }));}
            start.countDown();var results=new ArrayList<String>();for(var job:jobs)results.add(job.get(20,TimeUnit.SECONDS));
            String status=jdbc.queryForObject("SELECT status FROM orders WHERE id=?",String.class,id);
            if(mixed){assertEquals(1,Collections.frequency(results,"INVALID_ORDER_STATE"));assertTrue(Set.of("PAID","CANCELLED").contains(status));}
            else{assertEquals(10,Collections.frequency(results,"CANCELLED"));assertEquals("CANCELLED",status);}
            assertEquals("PAID".equals(status)?28:30,jdbc.queryForObject("SELECT stock FROM product WHERE id=105",Integer.class));
        }finally{pool.shutdownNow();assertTrue(pool.awaitTermination(20,TimeUnit.SECONDS));cleanup(user);}
    }
    @Test void secondStockRestoreFailureRollsBackFirstRestoreAndStatus(){
        long user=user();try{
            long id=create(user,true);jdbc.update("UPDATE product SET stock=1000000 WHERE id=105");
            var error=assertThrows(BusinessException.class,()->orders.cancel(user,id));assertEquals("STOCK_LIMIT_EXCEEDED",error.getCode());
            assertEquals(119,jdbc.queryForObject("SELECT stock FROM product WHERE id=101",Integer.class));
            assertEquals(1000000,jdbc.queryForObject("SELECT stock FROM product WHERE id=105",Integer.class));
            assertEquals("PENDING_PAYMENT",jdbc.queryForObject("SELECT status FROM orders WHERE id=?",String.class,id));
        }finally{cleanup(user);}
    }
}
