package com.campus.stationery.common.exception;

import com.campus.stationery.common.response.ErrorResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import java.util.LinkedHashMap;

// AI辅助初稿：只返回可公开的中文错误，详细服务异常留在服务端日志。
@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    @ExceptionHandler(BusinessException.class)
    ResponseEntity<ErrorResponse> business(BusinessException ex) {
        return ResponseEntity.status(ex.getStatus()).body(ErrorResponse.of(ex.getCode(), ex.getMessage()));
    }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ErrorResponse> validation(MethodArgumentNotValidException ex) {
        var fields = new LinkedHashMap<String, String>();
        ex.getBindingResult().getFieldErrors().forEach(e -> fields.putIfAbsent(e.getField(), e.getDefaultMessage()));
        return ResponseEntity.badRequest().body(new ErrorResponse("VALIDATION_ERROR", "请求参数不合法", fields));
    }
    @ExceptionHandler({HttpMessageNotReadableException.class, HandlerMethodValidationException.class,
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,
            org.springframework.web.bind.MissingServletRequestParameterException.class})
    ResponseEntity<ErrorResponse> malformed(Exception ex) {
        return ResponseEntity.badRequest().body(ErrorResponse.of("VALIDATION_ERROR", "请求参数格式不合法"));
    }
    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ErrorResponse> missing(NoResourceFoundException ex) {
        return ResponseEntity.status(404).body(ErrorResponse.of("RESOURCE_NOT_FOUND", "资源不存在"));
    }
    @ExceptionHandler(org.springframework.web.HttpMediaTypeNotSupportedException.class)
    ResponseEntity<ErrorResponse> unsupported(Exception ex){return ResponseEntity.status(415).body(ErrorResponse.of("UNSUPPORTED_MEDIA_TYPE","请求内容类型不支持"));}
    @ExceptionHandler(org.springframework.web.multipart.MultipartException.class)
    ResponseEntity<ErrorResponse> invalidMultipart(Exception ex){return ResponseEntity.badRequest().body(ErrorResponse.of("VALIDATION_ERROR","上传请求格式不合法"));}
    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    ResponseEntity<ErrorResponse> tooLarge(Exception ex){return ResponseEntity.status(413).body(ErrorResponse.of("IMAGE_TOO_LARGE","图片上传超过大小限制，请压缩后重试"));}
    @ExceptionHandler(org.springframework.dao.PessimisticLockingFailureException.class)
    ResponseEntity<ErrorResponse> lockConflict(Exception ex) {
        return ResponseEntity.status(503).body(ErrorResponse.of("TRANSACTION_RETRY", "操作发生冲突，请重试"));
    }
    @ExceptionHandler(Exception.class)
    ResponseEntity<ErrorResponse> unexpected(Exception ex) {
        log.error("服务请求处理失败", ex);
        return ResponseEntity.internalServerError().body(ErrorResponse.of("INTERNAL_ERROR", "服务暂时不可用"));
    }
}
