package com.campus.stationery.cart;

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

// AI辅助：独立连接/事务的并发写入，不以单线程或内存模型代替MySQL锁验证。
@SpringBootTest @ActiveProfiles("test")
class CartConcurrencyTest {
    @Autowired CartService service; @Autowired JdbcTemplate jdbc;
    @Test void concurrentFirstAddsMergeWithoutLostUpdates() throws Exception {race(0,20,20);}
    @Test void concurrentAddsCannotExceed99() throws Exception {race(97,8,2);}
    void race(int initial,int attempts,int expectedSuccess) throws Exception {
        String name="race_"+UUID.randomUUID().toString().substring(0,8);
        jdbc.update("INSERT INTO app_user(username,email,password_hash,role,created_at,updated_at) VALUES(?,?,'test-hash','CUSTOMER',NOW(3),NOW(3))",name,name+"@example.com");
        long id=jdbc.queryForObject("SELECT id FROM app_user WHERE username=?",Long.class,name);
        var executor=Executors.newFixedThreadPool(4);var start=new CountDownLatch(1);
        try {
            if(initial>0) service.add(id,101,initial);
            List<Future<Boolean>> jobs=new ArrayList<>();
            for(int i=0;i<attempts;i++) jobs.add(executor.submit(()->{
                assertTrue(start.await(10,TimeUnit.SECONDS));
                try {service.add(id,101,1);return true;}
                catch(BusinessException ex) {assertEquals("QUANTITY_LIMIT_EXCEEDED",ex.getCode());return false;}
            }));
            start.countDown();int succeeded=0;
            for(var job:jobs) if(job.get(20,TimeUnit.SECONDS)) succeeded++;
            assertEquals(expectedSuccess,succeeded);
            assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM cart_item WHERE user_id=?",Integer.class,id));
            assertEquals(initial+expectedSuccess,jdbc.queryForObject("SELECT quantity FROM cart_item WHERE user_id=?",Integer.class,id));
            assertEquals(120,jdbc.queryForObject("SELECT stock FROM product WHERE id=101",Integer.class));
        } finally {
            executor.shutdownNow();assertTrue(executor.awaitTermination(20,TimeUnit.SECONDS));
            jdbc.update("DELETE FROM cart_item WHERE user_id=?",id);jdbc.update("DELETE FROM app_user WHERE id=?",id);
        }
    }
}
