package com.campus.stationery.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class DatabaseBootstrapTest {
    @Autowired JdbcTemplate jdbc;
    @Test void realMySqlContainsSchemaAndDemoData() {
        String database = jdbc.queryForObject("SELECT DATABASE()", String.class);
        assertEquals("campus_stationery_test", database);
        assertTrue(jdbc.queryForObject("SELECT VERSION()", String.class).startsWith("8."));
        assertEquals(5, jdbc.queryForObject("SELECT COUNT(*) FROM category", Integer.class));
        assertEquals(18, jdbc.queryForObject("SELECT COUNT(*) FROM product", Integer.class));
        assertEquals(16, jdbc.queryForObject("SELECT COUNT(*) FROM product WHERE status='ON_SALE'", Integer.class));
    }
}
