package com.campus.stationery.order;

import com.campus.stationery.order.service.OrderService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "notifications.public-site-url=https://shop.example.test/")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ShipmentEmailLinkTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired OrderService orders;

    @Test void shipmentEmailLinksToOrderWithoutGrantingAccessOrConfirmingReceipt() throws Exception {
        var fixture = new OrderLifecycleTest();
        fixture.mvc = mvc;
        fixture.jdbc = jdbc;
        fixture.json = json;
        fixture.setup();
        String id = fixture.create().get("id").asText();
        fixture.action(id, "mock-payment", 200);
        orders.ship(Long.parseLong(id));
        orders.ship(Long.parseLong(id));

        String body = jdbc.queryForObject("SELECT body FROM email_notification WHERE order_id=?", String.class, Long.parseLong(id));
        assertTrue(body.contains("https://shop.example.test/orders/" + id));
        assertTrue(body.contains("收到商品后") && body.contains("确认收货"));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM email_notification WHERE order_id=?", Integer.class, Long.parseLong(id)));

        String orderPath = "/api/orders/" + id;
        mvc.perform(get(orderPath)).andExpect(status().isUnauthorized());
        mvc.perform(get(orderPath).with(user(fixture.other))).andExpect(status().isNotFound());
        mvc.perform(get(orderPath).with(user(fixture.owner))).andExpect(jsonPath("$.status").value("SHIPPED"));
        mvc.perform(post(orderPath + "/confirm-receipt").with(user(fixture.other)).with(csrf())
                .contentType("application/json").content("{}")).andExpect(status().isNotFound());
        assertEquals("COMPLETED", fixture.action(id, "confirm-receipt", 200).get("status").asText());
    }
}
