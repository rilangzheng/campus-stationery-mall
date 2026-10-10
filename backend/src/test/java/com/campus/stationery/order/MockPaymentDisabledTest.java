package com.campus.stationery.order;
import com.campus.stationery.order.service.OrderService;
import com.campus.stationery.order.dto.CreateOrderRequest;
import com.campus.stationery.cart.service.CartService;
import com.campus.stationery.common.exception.BusinessException;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties="payment.mode=disabled") @ActiveProfiles("test") @Transactional
class MockPaymentDisabledTest {
    @Autowired OrderService orders;@Autowired CartService carts;@Autowired JdbcTemplate jdbc;
    @Test void disabledPaymentIs404AndOnlyCancelIsAvailable(){
        jdbc.update("INSERT INTO app_user(username,email,password_hash,role,created_at,updated_at) VALUES('mock_off','mock_off@example.com','test-hash','CUSTOMER',NOW(3),NOW(3))");
        long user=jdbc.queryForObject("SELECT id FROM app_user WHERE username='mock_off'",Long.class);carts.add(user,105,1);
        var order=orders.createOrder(user,new CreateOrderRequest(UUID.randomUUID().toString(),List.of(new CreateOrderRequest.Item("105",1)),new CreateOrderRequest.Receiver("演示","00000000000","校园A栋"))).order();
        assertEquals(List.of("CANCEL"),order.allowedActions());
        assertEquals(404,assertThrows(BusinessException.class,()->orders.mockPayment(user,Long.parseLong(order.id()))).getStatus().value());
        assertEquals("PENDING_PAYMENT",orders.detail(user,Long.parseLong(order.id())).status());
    }
}
