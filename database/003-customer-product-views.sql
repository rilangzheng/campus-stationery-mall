-- 新库在基础DDL之后执行。现有库可以重复执行本迁移。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS customer_product_view (
    id BIGINT NOT NULL AUTO_INCREMENT,
    customer_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL COMMENT '浏览时的商品标识',
    product_name VARCHAR(100) NOT NULL COMMENT '浏览时的商品名称快照',
    viewed_at DATETIME(3) NOT NULL COMMENT '北京时间',
    PRIMARY KEY (id),
    KEY idx_customer_view_time (customer_id, viewed_at, id),
    CONSTRAINT fk_customer_view_user FOREIGN KEY (customer_id) REFERENCES app_user(id)
        ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='登录顾客的商品详情浏览记录';
