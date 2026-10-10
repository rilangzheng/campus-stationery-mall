package com.campus.stationery.order;
import com.campus.stationery.notification.*;
import com.campus.stationery.order.service.OrderService;
import com.campus.stationery.cart.service.CartService;
import com.campus.stationery.order.dto.CreateOrderRequest;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest @ActiveProfiles("test")
class NotificationClaimTransactionTest {
 @Autowired OrderService orders;@Autowired CartService carts;@Autowired JdbcTemplate jdbc;@Autowired NotificationStore store;
 AdminShipmentTransactionTest fixture(){var f=new AdminShipmentTransactionTest();f.orders=orders;f.carts=carts;f.jdbc=jdbc;return f;}
 @Test void onlyOneConcurrentWorkerClaims() throws Exception{var f=fixture();long user=f.user();var pool=Executors.newFixedThreadPool(4);var start=new CountDownLatch(1);try{long order=f.paid(user);orders.ship(order);long task=jdbc.queryForObject("SELECT id FROM email_notification WHERE order_id=?",Long.class,order);var jobs=new ArrayList<Future<MailTask>>();for(int i=0;i<8;i++)jobs.add(pool.submit(()->{assertTrue(start.await(10,TimeUnit.SECONDS));return store.claim(task);}));start.countDown();int claims=0;for(var job:jobs)if(job.get(20,TimeUnit.SECONDS)!=null)claims++;assertEquals(1,claims);assertEquals(1,jdbc.queryForObject("SELECT attempts FROM email_notification WHERE id=?",Integer.class,task));}finally{pool.shutdownNow();assertTrue(pool.awaitTermination(20,TimeUnit.SECONDS));f.cleanup(user);}}
 @Test void adminCancellationCompetingWithPaymentHasOneOutcome() throws Exception{var f=fixture();long user=f.user();var pool=Executors.newFixedThreadPool(2);var start=new CountDownLatch(1);try{carts.add(user,105,2);long id=Long.parseLong(orders.createOrder(user,new CreateOrderRequest(UUID.randomUUID().toString(),List.of(new CreateOrderRequest.Item("105",2)),new CreateOrderRequest.Receiver("演示","00000000000","校园A栋"))).order().id());var a=pool.submit(()->{start.await();try{orders.adminCancel(id);return true;}catch(com.campus.stationery.common.exception.BusinessException ex){assertEquals("INVALID_ORDER_STATE",ex.getCode());return false;}});var b=pool.submit(()->{start.await();try{orders.mockPayment(user,id);return true;}catch(com.campus.stationery.common.exception.BusinessException ex){assertEquals("INVALID_ORDER_STATE",ex.getCode());return false;}});start.countDown();boolean cancelled=a.get(20,TimeUnit.SECONDS),paid=b.get(20,TimeUnit.SECONDS);assertNotEquals(cancelled,paid);assertEquals(cancelled?30:28,jdbc.queryForObject("SELECT stock FROM product WHERE id=105",Integer.class));assertEquals(cancelled?"CANCELLED":"PAID",jdbc.queryForObject("SELECT status FROM orders WHERE id=?",String.class,id));}finally{pool.shutdownNow();assertTrue(pool.awaitTermination(20,TimeUnit.SECONDS));f.cleanup(user);}}
}
