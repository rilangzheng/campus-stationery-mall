package com.campus.stationery.catalog.dto;

import com.campus.stationery.common.validation.IdParser;
import org.springframework.util.MultiValueMap;
import java.util.Set;

// AI辅助初稿：拒绝未知/重复参数；用long计算偏移，避免大页码整数溢出。
public record ProductQuery(int page, int size, String keyword, Long categoryId) {
    public static ProductQuery from(MultiValueMap<String, String> params) {
        var allowed = Set.of("page", "size", "keyword", "categoryId");
        params.forEach((key, values) -> {
            if (!allowed.contains(key) || values.size() != 1) throw IdParser.invalid(key);
        });
        int page = number(params.getFirst("page"), 1, Integer.MAX_VALUE, "page");
        int size = number(params.getFirst("size"), 10, 50, "size");
        String keyword = params.getFirst("keyword");
        if (keyword != null) {
            keyword = keyword.strip();
            if (keyword.codePointCount(0, keyword.length()) > 100) throw IdParser.invalid("keyword");
            if (keyword.isEmpty()) keyword = null;
        }
        String category = params.getFirst("categoryId");
        return new ProductQuery(page, size, keyword,
                category == null ? null : IdParser.positive(category, "categoryId"));
    }
    private static int number(String value, int fallback, int max, String field) {
        if (value == null) return fallback;
        long parsed = IdParser.positive(value, field);
        if (parsed > max) throw IdParser.invalid(field);
        return (int) parsed;
    }
    public long offset() { return (page - 1L) * size; }
    public String keywordPattern() {
        if (keyword == null) return null;
        return "%" + keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }
}
