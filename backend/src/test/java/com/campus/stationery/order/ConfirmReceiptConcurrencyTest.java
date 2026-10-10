package com.campus.stationery.order;
import com.campus.stationery.order.service.OrderService;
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
class ConfirmReceiptConcurrencyTest {
    @Autowired OrderService orders;@Autowired CartService carts;@Autowired JdbcTemplate jdbc;
    @Test void concurrentReceiptAndRepeatedShipmentNeverRegressOrDuplicateTask() throws Exception {
        var fixture=new AdminShipmentTransactionTest();fixture.orders=orders;fixture.carts=carts;fixture.jdbc=jdbc;
        long user=fixture.user();var pool=Executors.newFixedThreadPool(4);var start=new CountDownLatch(1);
        try{
            long id=fixture.paid(user);orders.ship(id);var confirmations=new ArrayList<Future<com.campus.stationery.order.dto.OrderDetail>>();var shipments=new ArrayList<Future<String>>();
            for(int i=0;i<8;i++){
                confirmations.add(pool.submit(()->{assertTrue(start.await(10,TimeUnit.SECONDS));return orders.confirmReceipt(user,id);}));
                if(i<4)shipments.add(pool.submit(()->{assertTrue(start.await(10,TimeUnit.SECONDS));return orders.ship(id).order().status();}));
            }
            start.countDown();var timestamps=new HashSet<java.time.OffsetDateTime>();for(var job:confirmations){var result=job.get(20,TimeUnit.SECONDS);assertEquals("COMPLETED",result.status());timestamps.add(result.completedAt());}assertEquals(1,timestamps.size());assertFalse(timestamps.contains(null));
            for(var job:shipments)assertTrue(Set.of("SHIPPED","COMPLETED").contains(job.get(20,TimeUnit.SECONDS)));
            assertEquals("COMPLETED",orders.detail(user,id).status());assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM email_notification WHERE order_id=?",Integer.class,id));assertEquals(28,jdbc.queryForObject("SELECT stock FROM product WHERE id=105",Integer.class));
        }finally{pool.shutdownNow();assertTrue(pool.awaitTermination(20,TimeUnit.SECONDS));fixture.cleanup(user);}
    }
}
