package com.campus.stationery.customer;

import com.campus.stationery.common.validation.IdParser;
import java.util.Locale;
import java.util.Set;
import org.springframework.util.MultiValueMap;

record PageQuery(int page, int size, String keyword) {
    static PageQuery parse(MultiValueMap<String, String> params, Set<String> allowed) {
        params.forEach((key, values) -> {
            if (!allowed.contains(key) || values.size() != 1) throw IdParser.invalid(key);
        });
        String keyword = params.getFirst("keyword");
        if (keyword != null) {
            keyword = keyword.strip().toLowerCase(Locale.ROOT);
            if (keyword.codePointCount(0, keyword.length()) > 20) throw IdParser.invalid("keyword");
            if (keyword.isEmpty()) keyword = null;
        }
        return new PageQuery(number(params.getFirst("page"), 1, Integer.MAX_VALUE, "page"),
                number(params.getFirst("size"), 10, 50, "size"), keyword);
    }

    private static int number(String value, int fallback, int max, String field) {
        if (value == null) return fallback;
        long parsed = IdParser.positive(value, field);
        if (parsed > max) throw IdParser.invalid(field);
        return (int) parsed;
    }

    public long offset() {
        return (page - 1L) * size;
    }

    public String pattern() {
        if (keyword == null) return null;
        return "%" + keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }
}
