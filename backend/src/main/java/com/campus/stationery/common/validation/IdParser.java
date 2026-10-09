package com.campus.stationery.common.validation;

import com.campus.stationery.common.exception.BusinessException;
import org.springframework.http.HttpStatus;

// AI辅助初稿：先检查ASCII十进制格式，再检查long溢出，禁止符号和小数。
public final class IdParser {
    private IdParser() {}
    public static long positive(String value, String field) {
        if (value == null || value.length() > 19 || !value.matches("[0-9]+")) throw invalid(field);
        try {
            long parsed = Long.parseLong(value);
            if (parsed < 1) throw invalid(field);
            return parsed;
        } catch (NumberFormatException ex) {
            throw invalid(field);
        }
    }
    public static BusinessException invalid(String field) {
        return new BusinessException("VALIDATION_ERROR", field + "参数不合法", HttpStatus.BAD_REQUEST);
    }
}
