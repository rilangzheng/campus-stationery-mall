-- 校园文具与学习用品商城：初始结构 v1.0
-- 依据 docs/03-数据库设计.md；MySQL 8.0.16+ / InnoDB。
-- 必须由调用者选择空数据库：本文件不包含 CREATE DATABASE、USE 或 DROP。
-- 不使用 IF NOT EXISTS，以免已有表结构被误当作已成功初始化。
-- MySQL DDL会隐式提交；失败时应检查已创建表，不要在已有业务库反复导入。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_ai_ci;
SET SESSION time_zone = '+08:00';
SET SESSION sql_mode = 'STRICT_ALL_TABLES,NO_ENGINE_SUBSTITUTION';

CREATE TABLE app_user (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '用户ID',
    username VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '归一化小写用户名',
    email VARCHAR(254) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '归一化小写邮箱',
    password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt哈希，由应用生成',
    role VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'CUSTOMER',
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username (username),
    UNIQUE KEY uk_user_email (email),
    CONSTRAINT ck_user_role CHECK (role IN ('CUSTOMER', 'ADMIN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户';

CREATE TABLE category (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(50) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_category_name (name),
    CONSTRAINT ck_category_sort CHECK (sort_order BETWEEN 0 AND 9999)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品分类';

CREATE TABLE product (
    id BIGINT NOT NULL AUTO_INCREMENT,
    category_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    specification VARCHAR(100) NOT NULL,
    description TEXT NOT NULL,
    image_path VARCHAR(255) NULL DEFAULT NULL,
    price DECIMAL(10,2) NOT NULL,
    stock INT NOT NULL DEFAULT 0 COMMENT '可售库存，不含订单预占量',
    status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'OFF_SALE',
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_product_category_status (category_id, status),
    KEY idx_product_created (created_at, id),
    CONSTRAINT fk_product_category FOREIGN KEY (category_id) REFERENCES category(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_product_price CHECK (price > 0),
    CONSTRAINT ck_product_stock CHECK (stock BETWEEN 0 AND 1000000),
    CONSTRAINT ck_product_status CHECK (status IN ('ON_SALE', 'OFF_SALE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品';

CREATE TABLE cart_item (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity INT NOT NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_cart_user_product (user_id, product_id),
    KEY idx_cart_product (product_id),
    CONSTRAINT fk_cart_user FOREIGN KEY (user_id) REFERENCES app_user(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_cart_product FOREIGN KEY (product_id) REFERENCES product(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_cart_quantity CHECK (quantity BETWEEN 1 AND 99)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='购物车项';

CREATE TABLE orders (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_no CHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_id BIGINT NOT NULL,
    request_key CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    request_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    total_amount DECIMAL(10,2) NOT NULL,
    status VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'PENDING_PAYMENT',
    receiver_name VARCHAR(30) NOT NULL,
    receiver_phone CHAR(11) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    receiver_address VARCHAR(200) NOT NULL,
    notification_email VARCHAR(254) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    payment_method VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NULL DEFAULT NULL,
    paid_at DATETIME(3) NULL DEFAULT NULL,
    shipped_at DATETIME(3) NULL DEFAULT NULL,
    completed_at DATETIME(3) NULL DEFAULT NULL,
    cancelled_at DATETIME(3) NULL DEFAULT NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no),
    UNIQUE KEY uk_order_user_request (user_id, request_key),
    KEY idx_order_user_created (user_id, created_at, id),
    KEY idx_order_status_created (status, created_at, id),
    KEY idx_order_created (created_at, id),
    KEY idx_order_paid (paid_at),
    CONSTRAINT fk_order_user FOREIGN KEY (user_id) REFERENCES app_user(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_order_amount CHECK (total_amount > 0),
    CONSTRAINT ck_order_status CHECK (status IN ('PENDING_PAYMENT', 'PAID', 'SHIPPED', 'COMPLETED', 'CANCELLED')),
    -- IS NOT NULL不能省略：CHECK对UNKNOWN不会当作FALSE拒绝。
    CONSTRAINT ck_order_state_fields CHECK (
        (status = 'PENDING_PAYMENT' AND payment_method IS NULL AND paid_at IS NULL
            AND shipped_at IS NULL AND completed_at IS NULL AND cancelled_at IS NULL)
        OR (status = 'PAID' AND payment_method IS NOT NULL AND payment_method = 'MOCK'
            AND paid_at IS NOT NULL AND shipped_at IS NULL AND completed_at IS NULL AND cancelled_at IS NULL)
        OR (status = 'SHIPPED' AND payment_method IS NOT NULL AND payment_method = 'MOCK'
            AND paid_at IS NOT NULL AND shipped_at IS NOT NULL AND completed_at IS NULL AND cancelled_at IS NULL)
        OR (status = 'COMPLETED' AND payment_method IS NOT NULL AND payment_method = 'MOCK'
            AND paid_at IS NOT NULL AND shipped_at IS NOT NULL AND completed_at IS NOT NULL AND cancelled_at IS NULL)
        OR (status = 'CANCELLED' AND payment_method IS NULL AND paid_at IS NULL
            AND shipped_at IS NULL AND completed_at IS NULL AND cancelled_at IS NOT NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订单主表';

CREATE TABLE order_item (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    product_name VARCHAR(100) NOT NULL COMMENT '购买时名称快照',
    specification VARCHAR(100) NOT NULL COMMENT '购买时规格快照',
    unit_price DECIMAL(10,2) NOT NULL,
    quantity INT NOT NULL,
    line_total DECIMAL(10,2) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_item_order_product (order_id, product_id),
    KEY idx_item_product (product_id),
    CONSTRAINT fk_item_order FOREIGN KEY (order_id) REFERENCES orders(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_item_product FOREIGN KEY (product_id) REFERENCES product(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_item_quantity CHECK (quantity BETWEEN 1 AND 99),
    CONSTRAINT ck_item_price CHECK (unit_price > 0),
    CONSTRAINT ck_item_total CHECK (line_total > 0 AND line_total = unit_price * quantity)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订单商品快照';

CREATE TABLE email_notification (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    type VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'SHIPMENT',
    recipient VARCHAR(254) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    subject VARCHAR(200) NOT NULL,
    body TEXT NOT NULL,
    status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'PENDING',
    attempts INT NOT NULL DEFAULT 0,
    next_attempt_at DATETIME(3) NULL DEFAULT NULL,
    processing_started_at DATETIME(3) NULL DEFAULT NULL,
    processing_token CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL DEFAULT NULL,
    sent_at DATETIME(3) NULL DEFAULT NULL,
    last_error VARCHAR(1000) NULL DEFAULT NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_notification_order_type (order_id, type),
    KEY idx_notification_due (status, next_attempt_at),
    KEY idx_notification_processing (status, processing_started_at),
    CONSTRAINT fk_notification_order FOREIGN KEY (order_id) REFERENCES orders(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_notification_type CHECK (type = 'SHIPMENT'),
    CONSTRAINT ck_notification_status CHECK (status IN ('PENDING', 'PROCESSING', 'SENT', 'FAILED')),
    CONSTRAINT ck_notification_attempts CHECK (attempts BETWEEN 0 AND 3)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='持久化发货邮件任务';
