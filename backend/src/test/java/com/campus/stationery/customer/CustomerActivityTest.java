package com.campus.stationery.customer;

import com.campus.stationery.auth.model.AppPrincipal;
import com.campus.stationery.auth.model.UserAccount;
import com.campus.stationery.cart.service.CartService;
import com.campus.stationery.order.dto.CreateOrderRequest;
import com.campus.stationery.order.service.OrderService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CustomerActivityTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired CartService carts;
    @Autowired OrderService orders;
    AppPrincipal customer;
    AppPrincipal other;
    AppPrincipal admin;

    @BeforeEach void fixtures() {
        customer = account("activity_one", "CUSTOMER");
        other = account("activity_two", "CUSTOMER");
        admin = account("activity_admin", "ADMIN");
    }

    @Test void customersAreSearchableAndOnlyAdminsMayReadThem() throws Exception {
        String api = "/api/admin/customers";
        mvc.perform(get(api)).andExpect(status().isUnauthorized());
        mvc.perform(get(api).with(user(customer))).andExpect(status().isForbidden());
        mvc.perform(get(api).with(user(admin)).param("keyword", " ACTIVITY_ ").param("size", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.items[0].id").value(other.id().toString()))
                .andExpect(jsonPath("$.items[0].email").doesNotExist())
                .andExpect(jsonPath("$.items[0].passwordHash").doesNotExist());
        mvc.perform(get(api + "/" + customer.id()).with(user(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.username").value(customer.getUsername()));
        mvc.perform(get(api + "/" + admin.id()).with(user(admin))).andExpect(status().isNotFound());
        mvc.perform(get(api).with(user(admin)).param("size", "51")).andExpect(status().isBadRequest());
    }

    @Test void onlyExplicitCustomerRequestsRecordVisibleProducts() throws Exception {
        String event = "/api/customer-activity/product-views/";
        String views = "/api/admin/customers/" + customer.id() + "/product-views";
        mvc.perform(get("/api/products/105").with(user(customer))).andExpect(status().isOk());
        mvc.perform(post(event + "105").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(post(event + "105").with(user(admin)).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(post(event + "105").with(user(customer))).andExpect(status().isForbidden());
        mvc.perform(post(event + "104").with(user(customer)).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(post(event + "105").with(user(customer)).with(csrf())).andExpect(status().isNoContent());
        jdbc.update("UPDATE product SET name='更名夹具' WHERE id=105");
        mvc.perform(get(views).with(user(admin))).andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].productId").value("105"))
                .andExpect(jsonPath("$.items[0].productName").value(org.hamcrest.Matchers.not("更名夹具")))
                .andExpect(jsonPath("$.items[0].viewedAt").value(org.hamcrest.Matchers.endsWith("+08:00")));
        mvc.perform(get("/api/admin/customers/" + other.id() + "/product-views").with(user(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
    }

    @Test void purchaseHistoryUsesPaymentAndIsScopedToTheCustomer() throws Exception {
        long paidId = placeOrder(customer.id());
        orders.mockPayment(customer.id(), paidId);
        placeOrder(customer.id());
        orders.mockPayment(other.id(), placeOrder(other.id()));
        String path = "/api/admin/customers/" + customer.id() + "/purchases";
        mvc.perform(get(path).with(user(customer))).andExpect(status().isForbidden());
        mvc.perform(get(path).with(user(admin))).andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].orderId").value(Long.toString(paidId)))
                .andExpect(jsonPath("$.items[0].totalAmount").value("12.50"))
                .andExpect(jsonPath("$.items[0].paidAt").value(org.hamcrest.Matchers.endsWith("+08:00")))
                .andExpect(jsonPath("$.items[0].receiverAddress").doesNotExist());
    }

    private AppPrincipal account(String name, String role) {
        jdbc.update("INSERT INTO app_user(username,email,password_hash,role,created_at,updated_at) VALUES(?,?,'test-hash',?,NOW(3),NOW(3))",
                name, name + "@example.test", role);
        long id = jdbc.queryForObject("SELECT id FROM app_user WHERE username=?", Long.class, name);
        return new AppPrincipal(new UserAccount(id, name, name + "@example.test", "test-hash", role, LocalDateTime.now()));
    }

    private long placeOrder(long customerId) {
        carts.add(customerId, 105, 1);
        var request = new CreateOrderRequest(UUID.randomUUID().toString(),
                List.of(new CreateOrderRequest.Item("105", 1)),
                new CreateOrderRequest.Receiver("演示", "00000000000", "校园A栋"));
        return Long.parseLong(orders.createOrder(customerId, request).order().id());
    }
}
