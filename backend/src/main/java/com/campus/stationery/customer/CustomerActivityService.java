package com.campus.stationery.customer;

import com.campus.stationery.common.exception.BusinessException;
import com.campus.stationery.common.response.PageResponse;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class CustomerActivityService {
    private final CustomerActivityMapper mapper;
    private final Clock clock;

    CustomerActivityService(CustomerActivityMapper mapper, Clock clock) {
        this.mapper = mapper;
        this.clock = clock;
    }

    public void recordView(long customerId, long productId) {
        var now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS);
        if (mapper.recordView(customerId, productId, now) == 0) {
            throw new BusinessException("RESOURCE_NOT_FOUND", "商品不存在或已下架", HttpStatus.NOT_FOUND);
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<Customer> list(PageQuery page) {
        var pattern = page.pattern();
        var total = mapper.countCustomers(pattern);
        var items = mapper.customers(pattern, page.size(), page.offset()).stream()
                .map(CustomerActivityService::response).toList();
        return new PageResponse<>(items, total, page.page(), page.size());
    }

    public Customer customer(long id) {
        var row = mapper.customer(id);
        if (row == null) {
            throw new BusinessException("RESOURCE_NOT_FOUND", "顾客不存在", HttpStatus.NOT_FOUND);
        }
        return response(row);
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductView> views(long id, PageQuery page) {
        customer(id);
        var total = mapper.countViews(id);
        var items = mapper.views(id, page.size(), page.offset()).stream().map(row ->
                new ProductView(row.id().toString(), row.productId().toString(),
                        row.productName(), date(row.viewedAt()))).toList();
        return new PageResponse<>(items, total, page.page(), page.size());
    }

    @Transactional(readOnly = true)
    public PageResponse<Purchase> purchases(long id, PageQuery page) {
        customer(id);
        var total = mapper.countPurchases(id);
        var items = mapper.purchases(id, page.size(), page.offset()).stream().map(row ->
                new Purchase(row.orderId().toString(), row.orderNo(), row.status(),
                        row.totalAmount().toPlainString(), date(row.paidAt()))).toList();
        return new PageResponse<>(items, total, page.page(), page.size());
    }

    private static Customer response(CustomerActivityMapper.CustomerRow row) {
        return new Customer(row.id().toString(), row.username(), date(row.createdAt()));
    }

    private static OffsetDateTime date(LocalDateTime value) {
        return value.atOffset(ZoneOffset.ofHours(8));
    }

    public record Customer(String id, String username, OffsetDateTime createdAt) {}
    public record ProductView(String id, String productId, String productName, OffsetDateTime viewedAt) {}
    public record Purchase(String orderId, String orderNo, String status, String totalAmount, OffsetDateTime paidAt) {}
}
