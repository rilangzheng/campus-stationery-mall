package com.campus.stationery.catalog;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// AI辅助初稿：真实MySQL验证查询与JSON契约；特殊搜索数据只写测试库并回滚。
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CatalogIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    @Test void categoriesHaveStableOrderAndStringIds() throws Exception {
        mvc.perform(get("/api/categories")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(5))
                .andExpect(jsonPath("$.items[0].id").value("1"))
                .andExpect(jsonPath("$.items[0].name").value("书写用品"))
                .andExpect(jsonPath("$.items[4].sortOrder").value(50));
    }
    @Test void defaultPageContainsOnlyListedProducts() throws Exception {
        mvc.perform(get("/api/products")).andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(16)).andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(10)).andExpect(jsonPath("$.items.length()").value(10))
                .andExpect(jsonPath("$.items[0].id").value("117"));
    }
    @Test void secondPageHasSixRemainingProducts() throws Exception {
        mvc.perform(get("/api/products").param("page", "2")).andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(16)).andExpect(jsonPath("$.items.length()").value(6))
                .andExpect(jsonPath("$.items[0].id").value("107"));
    }
    @Test void keywordAndCategoryFiltersAgreeWithCount() throws Exception {
        mvc.perform(get("/api/products").param("keyword", "  横线笔记本  ").param("categoryId", "2"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.items[0].id").value("106"))
                .andExpect(jsonPath("$.items[1].id").value("105"));
    }
    @Test void unknownValidCategoryReturnsEmptyPage() throws Exception {
        mvc.perform(get("/api/products").param("categoryId", "99999"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.items").isEmpty());
    }
    @Test void pageBeyondEndPreservesTotal() throws Exception {
        mvc.perform(get("/api/products").param("page", "2147483647").param("size", "50"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(16))
                .andExpect(jsonPath("$.items").isEmpty());
    }
    @Test void detailPreservesMoneyNullAndTimezoneContract() throws Exception {
        mvc.perform(get("/api/products/105")).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("105")).andExpect(jsonPath("$.categoryId").value("2"))
                .andExpect(jsonPath("$.categoryName").value("纸品本册"))
                .andExpect(jsonPath("$.price").value("12.50"))
                .andExpect(jsonPath("$.imagePath").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.createdAt").value(org.hamcrest.Matchers.endsWith("+08:00")));
    }
    @Test void outOfStockListedProductStillHasDetail() throws Exception {
        mvc.perform(get("/api/products/107")).andExpect(status().isOk())
                .andExpect(jsonPath("$.stock").value(0)).andExpect(jsonPath("$.status").value("ON_SALE"));
    }
    @ParameterizedTest @CsvSource({"104", "118", "99999"})
    void hiddenOrMissingProductIs404(String id) throws Exception {
        mvc.perform(get("/api/products/" + id)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }
    @ParameterizedTest @CsvSource({"0", "-1", "abc", "9223372036854775808"})
    void invalidDetailIdIs400(String id) throws Exception {
        mvc.perform(get("/api/products/" + id)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }
    @ParameterizedTest @CsvSource({"page,0", "page,-1", "page,1.5", "page,2147483648",
            "size,0", "size,51", "size,abc", "categoryId,0", "categoryId,9223372036854775808"})
    void invalidQueryIs400(String field, String value) throws Exception {
        mvc.perform(get("/api/products").param(field, value)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }
    @Test void tooLongUnknownAndRepeatedQueryParamsAreRejected() throws Exception {
        for (var request : new org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder[]{
                get("/api/products").param("keyword", "字".repeat(101)),
                get("/api/products").param("status", "OFF_SALE"),
                get("/api/products").param("page", "1", "2")}) {
            mvc.perform(request).andExpect(status().isBadRequest());
        }
    }
    @Test void injectionShapedKeywordDoesNotExposeData() throws Exception {
        mvc.perform(get("/api/products").param("keyword", "' OR 1=1 --"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
    }
    @Test @Transactional void likeSpecialCharactersAreLiteral() throws Exception {
        jdbc.update("INSERT INTO product(category_id,name,specification,description,price,stock,status,created_at,updated_at) VALUES(1,?,?,?,1.00,2,'ON_SALE',NOW(3),NOW(3))",
                "百分%折_线\\本!", "test", "special keyword fixture");
        for (String keyword : new String[]{"%", "_", "\\", "!"}) {
            mvc.perform(get("/api/products").param("keyword", keyword))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1));
        }
    }
}
