package com.campus.stationery.order.service;

import com.campus.stationery.catalog.model.ProductStatus;
import com.campus.stationery.common.exception.BusinessException;
import com.campus.stationery.common.validation.IdParser;
import com.campus.stationery.common.response.PageResponse;
import com.campus.stationery.order.dto.*;
import com.campus.stationery.order.mapper.OrderMapper;
import com.campus.stationery.order.model.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.net.URI;
import java.security.*;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

// AI辅助：同用户写入共享购物车用户锁，不同用户按商品ID升序竞争库存。
@Service
public class OrderService {
    private static final BigDecimal MAX_AMOUNT=new BigDecimal("99999999.99");
    private final OrderMapper mapper;
    private final Clock clock;
    private final ObjectMapper json;
    private final Validator validator;
    private final boolean mockEnabled;
    private final String publicSiteOrigin;

    public OrderService(OrderMapper mapper, Clock clock, ObjectMapper json, Validator validator,
                        @Value("${payment.mode:disabled}") String paymentMode,
                        @Value("${notifications.public-site-url:}") String publicSiteUrl) {
        this.mapper = mapper;
        this.clock = clock;
        this.json = json;
        this.validator = validator;
        this.mockEnabled = "mock".equals(paymentMode);
        this.publicSiteOrigin = publicSiteOrigin(publicSiteUrl);
    }

    private static String publicSiteOrigin(String configuredUrl) {
        String origin = configuredUrl.strip();
        if (origin.isEmpty()) return "";
        URI uri = URI.create(origin);
        if (!("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                || uri.getHost() == null || uri.getRawUserInfo() != null || uri.getRawQuery() != null
                || uri.getRawFragment() != null || !(uri.getRawPath().isEmpty() || "/".equals(uri.getRawPath()))) {
            throw new IllegalArgumentException("PUBLIC_SITE_URL 必须为商城的 HTTP 或 HTTPS 站点地址");
        }
        return origin.endsWith("/") ? origin.substring(0, origin.length() - 1) : origin;
    }
    public record CreateResult(boolean created,OrderDetail order) {}
    // RC避免“尚不存在的幂等键”间隙锁与商品锁构成循环等待；显式行锁仍保留。
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public CreateResult createOrder(long userId,CreateOrderRequest request) {
        // 服务层也校验，避免内部调用绕过HTTP校验。
        if(request==null || !validator.validate(request).isEmpty()) throw IdParser.invalid("order");
        var quantities=new TreeMap<Long,Integer>();
        for(var item:request.items()) {
            long id=IdParser.positive(item.productId(),"productId");
            int total=quantities.merge(id,item.quantity(),Integer::sum);
            if(total>99) throw IdParser.invalid("quantity");
        }
        String key=request.requestKey().toLowerCase(Locale.ROOT);
        String hash=hash(quantities,request.receiver());
        String email=mapper.lockUserEmail(userId);
        if(email==null) throw missing();
        var existing=mapper.lockByKey(userId,key);
        if(existing!=null) {
            if(!hash.equals(existing.requestHash)) throw conflict("IDEMPOTENCY_CONFLICT","请求标识已用于不同的订单内容，请重新确认订单");
            return new CreateResult(false,response(existing));
        }
        var lines=new ArrayList<OrderItemRow>();
        BigDecimal amount=BigDecimal.ZERO;
        for(var selection:quantities.entrySet()) {
            long id=selection.getKey();int quantity=selection.getValue();
            var product=mapper.lockProduct(id);
            Integer cartQuantity=mapper.lockCartQuantity(userId,id);
            if(product==null || cartQuantity==null || cartQuantity!=quantity) throw conflict("CART_CHANGED","购物车内容已变化，请刷新并重新确认");
            if(product.getStatus()!=ProductStatus.ON_SALE) throw conflict("PRODUCT_UNAVAILABLE","商品已下架，请调整购物车");
            if(product.getStock()<quantity) throw conflict("INSUFFICIENT_STOCK","商品库存不足，请调整数量");
            var line=new OrderItemRow();line.productId=id;line.productName=product.getName();line.specification=product.getSpecification();
            line.unitPrice=product.getPrice();line.quantity=quantity;line.lineTotal=line.unitPrice.multiply(BigDecimal.valueOf(quantity));
            amount=amount.add(line.lineTotal);
            if(line.lineTotal.compareTo(MAX_AMOUNT)>0 || amount.compareTo(MAX_AMOUNT)>0) throw conflict("AMOUNT_LIMIT_EXCEEDED","订单金额超出允许范围");
            lines.add(line);
        }
        LocalDateTime now=LocalDateTime.now(clock).truncatedTo(java.time.temporal.ChronoUnit.MILLIS);
        var order=new OrderRow();order.orderNo=UUID.randomUUID().toString().replace("-","");order.userId=userId;
        order.requestKey=key;order.requestHash=hash;order.totalAmount=amount;order.status="PENDING_PAYMENT";
        order.receiverName=request.receiver().name();order.receiverPhone=request.receiver().phone();order.receiverAddress=request.receiver().address();
        order.notificationEmail=email;order.createdAt=now;order.updatedAt=now;
        mapper.insert(order);
        for(var line:lines) {
            line.orderId=order.id;mapper.insertItem(line);
            if(mapper.deductStock(line.productId,line.quantity,now)!=1) throw conflict("INSUFFICIENT_STOCK","商品库存不足");
            if(mapper.deleteCart(userId,line.productId)!=1) throw conflict("CART_CHANGED","购物车内容已变化");
        }
        return new CreateResult(true,response(order));
    }
    @Transactional(readOnly=true)
    public OrderDetail detail(long userId,long id) {
        var row=mapper.findOwn(userId,id);if(row==null) throw missing();return response(row);
    }
    @Transactional(readOnly=true)
    public PageResponse<OrderSummary> list(long userId,OrderQuery query){
        long total=mapper.countOwn(userId,query);
        var rows=mapper.listOwn(userId,query).stream().map(row->new OrderSummary(row.id.toString(),row.orderNo,row.status,money(row.totalAmount),row.paymentMethod,
            date(row.createdAt),date(row.paidAt),date(row.shippedAt),date(row.completedAt),date(row.cancelledAt),actions(row))).toList();
        return new PageResponse<>(rows,total,query.page(),query.size());
    }
    @Transactional
    public OrderDetail mockPayment(long userId,long id){
        if(!mockEnabled)throw missing();
        var order=mapper.lockOwn(userId,id);if(order==null)throw missing();
        if(Set.of("PAID","SHIPPED","COMPLETED").contains(order.status))return response(order);
        if(!"PENDING_PAYMENT".equals(order.status))throw invalidState();
        var now=LocalDateTime.now(clock).truncatedTo(java.time.temporal.ChronoUnit.MILLIS);
        if(mapper.markPaid(id,now)!=1)throw invalidState();
        order.status="PAID";order.paymentMethod="MOCK";order.paidAt=now;order.updatedAt=now;
        return response(order);
    }
    @Transactional
    public OrderDetail cancel(long userId,long id){
        var order=mapper.lockOwn(userId,id);if(order==null)throw missing();
        cancelLocked(order);return response(order);
    }
    @Transactional public AdminOrderDetail adminCancel(long id){
        var order=mapper.lockAdmin(id);if(order==null)throw missing();cancelLocked(order);return adminResponse(order);
    }
    private void cancelLocked(OrderRow order){
        if("CANCELLED".equals(order.status))return;
        long id=order.id;
        if(!"PENDING_PAYMENT".equals(order.status))throw invalidState();
        var now=LocalDateTime.now(clock).truncatedTo(java.time.temporal.ChronoUnit.MILLIS);
        // 明细按商品ID排序。状态与所有库存恢复在一个事务，失败不留下半次取消。
        for(var item:mapper.items(id)){
            if(mapper.lockProduct(item.productId)==null)throw missing();
            if(mapper.restoreStock(item.productId,item.quantity,now)!=1)throw conflict("STOCK_LIMIT_EXCEEDED","恢复库存将超过上限，请联系管理员核对库存");
        }
        if(mapper.markCancelled(id,now)!=1)throw invalidState();
        order.status="CANCELLED";order.cancelledAt=now;order.updatedAt=now;
    }
    private static BusinessException invalidState(){return conflict("INVALID_ORDER_STATE","当前订单状态不允许此操作");}
    @Transactional(readOnly=true)
    public PageResponse<OrderSummary> adminList(AdminOrderQuery query){
        long total=mapper.countAdmin(query);
        var rows=mapper.listAdmin(query).stream().map(row->new OrderSummary(row.id.toString(),row.orderNo,row.status,money(row.totalAmount),row.paymentMethod,
            date(row.createdAt),date(row.paidAt),date(row.shippedAt),date(row.completedAt),date(row.cancelledAt),adminActions(row))).toList();
        return new PageResponse<>(rows,total,query.page(),query.size());
    }
    @Transactional(readOnly=true)
    public AdminOrderDetail adminDetail(long id){var row=mapper.findAdmin(id);if(row==null)throw missing();return adminResponse(row);}
    // 同订单行锁串行化发货；状态与唯一通知任务在同一个事务中提交。
    @Transactional
    public AdminOrderDetail ship(long id){
        var row=mapper.lockAdmin(id);if(row==null)throw missing();
        if(Set.of("SHIPPED","COMPLETED").contains(row.status))return adminResponse(row);
        if(!"PAID".equals(row.status))throw invalidState();
        var now=LocalDateTime.now(clock).truncatedTo(java.time.temporal.ChronoUnit.MILLIS);
        if(mapper.markShipped(id,now)!=1)throw invalidState();
        String summary=mapper.items(id).stream().map(i->i.productName+"（"+i.specification+"）×"+i.quantity).collect(java.util.stream.Collectors.joining("\n"));
        String orderEntry = publicSiteOrigin.isEmpty()
                ? "请登录校园商城，在「我的订单」中打开该订单。"
                : "订单详情：" + publicSiteOrigin + "/orders/" + id + "\n打开链接后请登录下单账号。";
        String body = "您的订单 " + row.orderNo + " 已发货。\n商品：\n" + summary
                + "\n发货时间：" + now + "（北京时间）\n\n" + orderEntry
                + "\n收到商品后，请在订单详情页点击「确认收货」。";
        mapper.insertShipment(row, now, body);
        row.status="SHIPPED";row.shippedAt=now;row.updatedAt=now;
        return adminResponse(row);
    }
    private List<String> adminActions(OrderRow row){return "PAID".equals(row.status)?List.of("SHIP"):"PENDING_PAYMENT".equals(row.status)?List.of("CANCEL"):List.of();}
    private AdminOrderDetail adminResponse(OrderRow row){
        var task=mapper.notification(row.id);
        var notification=task==null?null:new AdminOrderDetail.Notification(task.id.toString(),task.type,task.status,task.attempts,task.recipient,date(task.nextAttemptAt),date(task.processingStartedAt),date(task.sentAt),task.lastError,date(task.updatedAt));
        return new AdminOrderDetail(response(row,task!=null&&"FAILED".equals(task.status)?List.of("RETRY_NOTIFICATION"):adminActions(row)),com.campus.stationery.auth.dto.UserResponse.from(mapper.customer(row.userId)),notification);
    }
    @Transactional
    public OrderDetail confirmReceipt(long userId,long id){
        var order=mapper.lockOwn(userId,id);if(order==null)throw missing();
        if("COMPLETED".equals(order.status))return response(order);
        if(!"SHIPPED".equals(order.status))throw invalidState();
        var now=LocalDateTime.now(clock).truncatedTo(java.time.temporal.ChronoUnit.MILLIS);
        if(mapper.markCompleted(id,now)!=1)throw invalidState();
        order.status="COMPLETED";order.completedAt=now;order.updatedAt=now;
        return response(order);
    }
    private List<String> actions(OrderRow row){
        if("SHIPPED".equals(row.status))return List.of("CONFIRM_RECEIPT");
        return "PENDING_PAYMENT".equals(row.status)?mockEnabled?List.of("MOCK_PAYMENT","CANCEL"):List.of("CANCEL"):List.of();
    }
    private String hash(SortedMap<Long,Integer> quantities,CreateOrderRequest.Receiver receiver) {
        // 明确字段顺序、ID十进制规范化、UTF-8紧凑JSON；不包含价格或邮箱。
        var items=quantities.entrySet().stream().map(e->{
            var item=new LinkedHashMap<String,Object>();item.put("productId",e.getKey().toString());item.put("quantity",e.getValue());return item;
        }).toList();
        var address=new LinkedHashMap<String,Object>();address.put("name",receiver.name());address.put("phone",receiver.phone());address.put("address",receiver.address());
        var content=new LinkedHashMap<String,Object>();content.put("items",items);content.put("receiver",address);
        try {return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(json.writeValueAsBytes(content)));}
        catch(Exception ex) {throw new IllegalStateException("订单摘要生成失败",ex);}
    }
    private OrderDetail response(OrderRow row) {
        return response(row,actions(row));
    }
    private OrderDetail response(OrderRow row,List<String> allowed) {
        var lines=mapper.items(row.id).stream().map(line->new OrderDetail.Item(line.id.toString(),line.productId.toString(),line.productName,line.specification,
                money(line.unitPrice),line.quantity,money(line.lineTotal))).toList();
        return new OrderDetail(row.id.toString(),row.orderNo,row.status,money(row.totalAmount),row.paymentMethod,
                date(row.createdAt),date(row.paidAt),date(row.shippedAt),date(row.completedAt),date(row.cancelledAt),allowed,
                new CreateOrderRequest.Receiver(row.receiverName,row.receiverPhone,row.receiverAddress),row.notificationEmail,lines);
    }
    private static OffsetDateTime date(LocalDateTime value) {return value==null?null:value.atOffset(ZoneOffset.ofHours(8));}
    private static String money(BigDecimal value) {return value.setScale(2).toPlainString();}
    private static BusinessException conflict(String code,String message) {return new BusinessException(code,message,HttpStatus.CONFLICT);}
    private static BusinessException missing() {return new BusinessException("RESOURCE_NOT_FOUND","订单或用户不存在",HttpStatus.NOT_FOUND);}
}
