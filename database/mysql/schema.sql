-- =====================================================================
-- 链枢 · 制造业供应链智能协同平台  MySQL 8.0 表结构
-- 字符集 utf8mb4 / InnoDB / 逻辑外键（不建物理 FOREIGN KEY，靠索引+服务层保证）
-- 约定：id BIGINT UNSIGNED（雪花）；created_at/updated_at 自动维护；deleted 软删
-- 与参考项目的对应关系见 docs/02-数据模型.md
-- =====================================================================

CREATE DATABASE IF NOT EXISTS `linkshu` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE `linkshu`;

-- ---------------------------------------------------------------------
-- 1. 系统与 RBAC（参考 Smart-Procurement 的 users/roles/permissions 改造）
-- ---------------------------------------------------------------------
CREATE TABLE `sys_user` (
  `id`            BIGINT UNSIGNED NOT NULL,
  `username`      VARCHAR(50)  NOT NULL COMMENT '登录名',
  `password_hash` VARCHAR(100) NOT NULL COMMENT 'BCrypt',
  `real_name`     VARCHAR(50)  DEFAULT NULL,
  `email`         VARCHAR(100) DEFAULT NULL,
  `phone`         VARCHAR(30)  DEFAULT NULL,
  `status`        VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/DISABLED',
  `last_login_at` DATETIME     DEFAULT NULL,
  `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`       TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_user_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统用户';

CREATE TABLE `sys_role` (
  `id`          BIGINT UNSIGNED NOT NULL,
  `code`        VARCHAR(50)  NOT NULL COMMENT 'ADMIN/PROCUREMENT_MANAGER/BUYER/APPROVER/WAREHOUSE',
  `name`        VARCHAR(50)  NOT NULL,
  `description` VARCHAR(255) DEFAULT NULL,
  `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_role_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色';

CREATE TABLE `sys_permission` (
  `id`          BIGINT UNSIGNED NOT NULL,
  `code`        VARCHAR(100) NOT NULL COMMENT '模块:动作，如 supplier:audit',
  `name`        VARCHAR(100) NOT NULL,
  `description` VARCHAR(255) DEFAULT NULL,
  `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_permission_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='权限点';

CREATE TABLE `sys_user_role` (
  `id`      BIGINT UNSIGNED NOT NULL,
  `user_id` BIGINT UNSIGNED NOT NULL,
  `role_id` BIGINT UNSIGNED NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_role` (`user_id`, `role_id`),
  KEY `idx_user_role_role` (`role_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户-角色';

CREATE TABLE `sys_role_permission` (
  `id`            BIGINT UNSIGNED NOT NULL,
  `role_id`       BIGINT UNSIGNED NOT NULL,
  `permission_id` BIGINT UNSIGNED NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_permission` (`role_id`, `permission_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色-权限';

-- ---------------------------------------------------------------------
-- 2. 品类与物料主档（新建）
-- ---------------------------------------------------------------------
CREATE TABLE `category` (
  `id`         BIGINT UNSIGNED NOT NULL,
  `parent_id`  BIGINT UNSIGNED NOT NULL DEFAULT 0,
  `code`       VARCHAR(50) NOT NULL COMMENT '品类编码，如 FASTENER / BOLT',
  `name`       VARCHAR(100) NOT NULL,
  `level`      TINYINT NOT NULL DEFAULT 1 COMMENT '1 大类 2 小类',
  `sort`       INT NOT NULL DEFAULT 0,
  `status`     VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_category_code` (`code`),
  KEY `idx_category_parent` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='品类字典';

CREATE TABLE `material` (
  `id`          BIGINT UNSIGNED NOT NULL,
  `code`        VARCHAR(50) NOT NULL COMMENT '物料编码',
  `name`        VARCHAR(255) NOT NULL,
  `spec`        VARCHAR(255) DEFAULT NULL COMMENT '规格，如 M10×50',
  `category_id` BIGINT UNSIGNED DEFAULT NULL,
  `unit`        VARCHAR(20) NOT NULL DEFAULT '个',
  `status`      VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_material_code` (`code`),
  KEY `idx_material_category` (`category_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='物料主档';

-- ---------------------------------------------------------------------
-- 3. 供应商域
--    supplier 基础字段参考 procurement-app-be Supplier；状态扩展 PENDING_REVIEW 等
--    supplier_document 参考 Smart-Procurement VendorDocument
-- ---------------------------------------------------------------------
CREATE TABLE `supplier` (
  `id`                  BIGINT UNSIGNED NOT NULL,
  `code`                VARCHAR(30) NOT NULL COMMENT 'SUP-0001 顺序号',
  `name`                VARCHAR(200) NOT NULL,
  `unified_credit_code` VARCHAR(30) DEFAULT NULL COMMENT '统一社会信用代码',
  `legal_rep`           VARCHAR(50) DEFAULT NULL,
  `scale`               VARCHAR(20) DEFAULT NULL COMMENT 'SMALL/MEDIUM/LARGE',
  `province`            VARCHAR(50) DEFAULT NULL,
  `city`                VARCHAR(50) DEFAULT NULL,
  `address`             VARCHAR(255) DEFAULT NULL,
  `contact_name`        VARCHAR(50) DEFAULT NULL,
  `contact_phone`       VARCHAR(30) DEFAULT NULL,
  `contact_email`       VARCHAR(100) DEFAULT NULL COMMENT '接收询价/PO 的邮箱',
  `status`              VARCHAR(30) NOT NULL DEFAULT 'PENDING_REVIEW'
                        COMMENT 'PENDING_REVIEW/ACTIVE/REJECTED/INACTIVE/BLACKLIST',
  `source`              VARCHAR(20) NOT NULL DEFAULT 'APPLY' COMMENT 'APPLY/IMPORT/MANUAL',
  `rating_total`        DECIMAL(5,2) DEFAULT NULL COMMENT '综合分快照',
  `rating_tag`          VARCHAR(20) NOT NULL DEFAULT 'NEW' COMMENT 'NEW/NORMAL',
  `approved_at`         DATETIME DEFAULT NULL,
  `approved_by`         BIGINT UNSIGNED DEFAULT NULL,
  `created_at`          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`             TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supplier_code` (`code`),
  KEY `idx_supplier_status` (`status`),
  KEY `idx_supplier_credit` (`unified_credit_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='供应商主档';

CREATE TABLE `supplier_application` (
  `id`             BIGINT UNSIGNED NOT NULL,
  `supplier_id`    BIGINT UNSIGNED DEFAULT NULL COMMENT '审核通过后回填',
  `applicant_name` VARCHAR(100) DEFAULT NULL,
  `payload`        JSON NOT NULL COMMENT '提交表单快照（含产品目录、联系人）',
  `status`         VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED',
  `reviewer_id`    BIGINT UNSIGNED DEFAULT NULL,
  `review_comment` VARCHAR(500) DEFAULT NULL,
  `reviewed_at`    DATETIME DEFAULT NULL,
  `created_at`     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_apply_supplier` (`supplier_id`),
  KEY `idx_apply_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='供应商注册申请';

CREATE TABLE `supplier_product` (
  `id`            BIGINT UNSIGNED NOT NULL,
  `supplier_id`   BIGINT UNSIGNED NOT NULL,
  `category_id`   BIGINT UNSIGNED NOT NULL,
  `material_name` VARCHAR(255) NOT NULL,
  `spec`          VARCHAR(255) DEFAULT NULL,
  `craft`         VARCHAR(255) DEFAULT NULL COMMENT '工艺能力',
  `capacity`      VARCHAR(100) DEFAULT NULL COMMENT '产能，如 50万件/月',
  `moq`           DECIMAL(18,3) DEFAULT NULL COMMENT '最小起订量',
  `unit`          VARCHAR(20) DEFAULT '个',
  `ref_price`     DECIMAL(18,4) DEFAULT NULL COMMENT '参考单价',
  `lead_time_days` INT DEFAULT NULL COMMENT '供货周期（天）',
  `status`        VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  `created_at`    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`       TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_product_supplier` (`supplier_id`),
  KEY `idx_product_category` (`category_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='供应商可供品类目录';

CREATE TABLE `supplier_qualification` (
  `id`            BIGINT UNSIGNED NOT NULL,
  `supplier_id`   BIGINT UNSIGNED NOT NULL,
  `qual_type`     VARCHAR(50) NOT NULL COMMENT 'BUSINESS_LICENSE/ISO9001/...',
  `cert_no`       VARCHAR(100) DEFAULT NULL,
  `issuer`        VARCHAR(200) DEFAULT NULL,
  `valid_from`    DATE DEFAULT NULL,
  `valid_until`   DATE DEFAULT NULL,
  `ocr_result`    JSON DEFAULT NULL COMMENT 'OCR 抽取结果',
  `verify_status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/PASSED/FAILED/MANUAL',
  `verified_by`   BIGINT UNSIGNED DEFAULT NULL,
  `verified_at`   DATETIME DEFAULT NULL,
  `created_at`    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`       TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_qual_supplier` (`supplier_id`),
  KEY `idx_qual_status` (`verify_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='供应资质';

CREATE TABLE `supplier_document` (
  `id`                BIGINT UNSIGNED NOT NULL,
  `supplier_id`       BIGINT UNSIGNED NOT NULL,
  `qualification_id`  BIGINT UNSIGNED DEFAULT NULL,
  `doc_type`          VARCHAR(50) NOT NULL COMMENT 'BUSINESS_LICENSE/QUALIFICATION/PRODUCT/OTHER',
  `object_key`        VARCHAR(500) NOT NULL COMMENT 'MinIO 对象键',
  `original_filename` VARCHAR(255) NOT NULL,
  `mime_type`         VARCHAR(100) DEFAULT NULL,
  `file_size`         BIGINT DEFAULT NULL,
  `parsed_text`       MEDIUMTEXT DEFAULT NULL COMMENT '解析文本（供向量化）',
  `vector_sync`       TINYINT NOT NULL DEFAULT 0 COMMENT '0 未同步 1 已同步 2 失败',
  `created_at`        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`           TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_doc_supplier` (`supplier_id`),
  KEY `idx_doc_sync` (`vector_sync`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='供应商文档';

CREATE TABLE `supplier_rating` (
  `id`                    BIGINT UNSIGNED NOT NULL,
  `supplier_id`           BIGINT UNSIGNED NOT NULL,
  `qualification_score`   DECIMAL(5,2) NOT NULL DEFAULT 0 COMMENT '资质分',
  `performance_score`     DECIMAL(5,2) DEFAULT NULL COMMENT '履约分，冷启动为空',
  `total_score`           DECIMAL(5,2) NOT NULL DEFAULT 0 COMMENT '综合分',
  `tag`                   VARCHAR(20) NOT NULL DEFAULT 'NEW' COMMENT 'NEW/NORMAL',
  `detail`                JSON DEFAULT NULL COMMENT '各维度得分与依据',
  `calculated_at`         DATETIME NOT NULL,
  `created_at`            DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_rating_supplier` (`supplier_id`, `calculated_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='供应商评级快照（保留历史）';

CREATE TABLE `trade_record` (
  `id`          BIGINT UNSIGNED NOT NULL,
  `supplier_id` BIGINT UNSIGNED NOT NULL,
  `po_id`       BIGINT UNSIGNED DEFAULT NULL,
  `inquiry_id`  BIGINT UNSIGNED DEFAULT NULL,
  `record_type` VARCHAR(30) NOT NULL COMMENT 'ON_TIME/DELAY/QUALITY_FAIL/REJECT/PO_TIMEOUT/QUOTE_RESPOND/QUOTE_MISS',
  `value`       DECIMAL(18,4) DEFAULT NULL COMMENT '比值或数量（如合格率 0.987）',
  `occurred_at` DATETIME NOT NULL,
  `consumed`    TINYINT NOT NULL DEFAULT 0 COMMENT '评级重算是否已消费',
  `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_trade_supplier` (`supplier_id`, `occurred_at`),
  KEY `idx_trade_consumed` (`consumed`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='交易履约记录';

-- ---------------------------------------------------------------------
-- 4. 需求域（参考 RAG 项目 procurement_requests + rfq_line_items 改造）
-- ---------------------------------------------------------------------
CREATE TABLE `procurement_demand` (
  `id`                  BIGINT UNSIGNED NOT NULL,
  `demand_no`           VARCHAR(30) NOT NULL COMMENT 'REQ-yyyyMMdd-xxx',
  `title`               VARCHAR(255) DEFAULT NULL,
  `raw_text`            TEXT DEFAULT NULL COMMENT '自然语言原文',
  `structured`          JSON DEFAULT NULL COMMENT 'AI 解析后的结构化结果',
  `status`              VARCHAR(30) NOT NULL DEFAULT 'DRAFT'
                        COMMENT 'DRAFT/PARSED/MATCHED/INQUIRING/EVALUATED/ORDERED/CLOSED/CANCELLED',
  `delivery_address`    VARCHAR(500) DEFAULT NULL,
  `expected_delivery_date` DATE DEFAULT NULL,
  `requested_by`        BIGINT UNSIGNED NOT NULL,
  `created_at`          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`             TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_demand_no` (`demand_no`),
  KEY `idx_demand_status` (`status`),
  KEY `idx_demand_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='采购需求';

CREATE TABLE `demand_item` (
  `id`                BIGINT UNSIGNED NOT NULL,
  `demand_id`         BIGINT UNSIGNED NOT NULL,
  `line_no`           INT NOT NULL,
  `material_id`       BIGINT UNSIGNED DEFAULT NULL,
  `material_code`     VARCHAR(50) DEFAULT NULL,
  `material_name`     VARCHAR(255) NOT NULL,
  `spec`              VARCHAR(255) DEFAULT NULL,
  `quantity`          DECIMAL(18,3) NOT NULL,
  `unit`              VARCHAR(20) DEFAULT '个',
  `target_price`      DECIMAL(18,4) DEFAULT NULL,
  `expected_delivery_date` DATE DEFAULT NULL,
  `created_at`        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_demand_item_demand` (`demand_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='采购需求明细';

-- ---------------------------------------------------------------------
-- 5. 询价与报价域（新建；quote_item 字段参考 RAG 的 vendor_rfq_responses）
-- ---------------------------------------------------------------------
CREATE TABLE `inquiry` (
  `id`          BIGINT UNSIGNED NOT NULL,
  `inquiry_no`  VARCHAR(30) NOT NULL COMMENT 'INQ-yyyyMMdd-xxx',
  `demand_id`   BIGINT UNSIGNED NOT NULL,
  `status`      VARCHAR(20) NOT NULL DEFAULT 'CREATED'
                COMMENT 'CREATED/SENT/PARTIAL/READY/EVALUATED/APPROVED/TIMEOUT/CANCELLED',
  `deadline`    DATETIME NOT NULL,
  `sent_at`     DATETIME DEFAULT NULL,
  `closed_at`   DATETIME DEFAULT NULL,
  `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_inquiry_no` (`inquiry_no`),
  KEY `idx_inquiry_demand` (`demand_id`),
  KEY `idx_inquiry_status_deadline` (`status`, `deadline`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='询价单';

CREATE TABLE `inquiry_supplier` (
  `id`           BIGINT UNSIGNED NOT NULL,
  `inquiry_id`   BIGINT UNSIGNED NOT NULL,
  `supplier_id`  BIGINT UNSIGNED NOT NULL,
  `send_status`  VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/SENT/FAILED',
  `sent_at`      DATETIME DEFAULT NULL,
  `retry_count`  INT NOT NULL DEFAULT 0,
  `last_error`   VARCHAR(500) DEFAULT NULL,
  `responded_at` DATETIME DEFAULT NULL COMMENT '首次回价时间',
  `created_at`   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_inquiry_supplier` (`inquiry_id`, `supplier_id`),
  KEY `idx_inq_sup_supplier` (`supplier_id`),
  KEY `idx_inq_sup_send` (`send_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='询价-供应商关联';

CREATE TABLE `access_token` (
  `id`             BIGINT UNSIGNED NOT NULL,
  `scope`          VARCHAR(10) NOT NULL COMMENT 'QUOTE/PO',
  `token_hash`     CHAR(64) NOT NULL COMMENT 'SHA-256(token)，不存明文',
  `inquiry_id`     BIGINT UNSIGNED DEFAULT NULL,
  `po_id`          BIGINT UNSIGNED DEFAULT NULL,
  `supplier_id`    BIGINT UNSIGNED NOT NULL,
  `expires_at`     DATETIME NOT NULL,
  `revoked_at`     DATETIME DEFAULT NULL,
  `visit_count`    INT NOT NULL DEFAULT 0,
  `first_visit_at` DATETIME DEFAULT NULL,
  `last_submit_at` DATETIME DEFAULT NULL,
  `created_at`     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_token_hash` (`token_hash`),
  KEY `idx_token_inquiry` (`inquiry_id`),
  KEY `idx_token_po` (`po_id`),
  KEY `idx_token_expires` (`expires_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='公开页一次性/时效性凭据';

CREATE TABLE `quote` (
  `id`               BIGINT UNSIGNED NOT NULL,
  `inquiry_id`       BIGINT UNSIGNED NOT NULL,
  `supplier_id`      BIGINT UNSIGNED NOT NULL,
  `version`          INT NOT NULL DEFAULT 1 COMMENT '同一供应商同询价每次提交 +1',
  `total_amount`     DECIMAL(18,4) NOT NULL DEFAULT 0,
  `tax_included`     TINYINT NOT NULL DEFAULT 1,
  `currency`         VARCHAR(10) NOT NULL DEFAULT 'CNY',
  `delivery_days`    INT DEFAULT NULL,
  `payment_terms`    VARCHAR(255) DEFAULT NULL,
  `valid_until`      DATE DEFAULT NULL COMMENT '报价有效期',
  `freight_included` TINYINT NOT NULL DEFAULT 1,
  `freight_amount`   DECIMAL(18,4) DEFAULT NULL,
  `moq`              DECIMAL(18,3) DEFAULT NULL,
  `supply_qty`       DECIMAL(18,3) DEFAULT NULL COMMENT '可供数量',
  `remark`           VARCHAR(1000) DEFAULT NULL,
  `attachment_key`   VARCHAR(500) DEFAULT NULL,
  `source`           VARCHAR(10) NOT NULL DEFAULT 'LINK' COMMENT 'LINK/MANUAL',
  `submit_ip`        VARCHAR(45) DEFAULT NULL,
  `submit_ua`        VARCHAR(255) DEFAULT NULL,
  `is_latest`        TINYINT NOT NULL DEFAULT 1,
  `created_at`       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_quote_inquiry_supplier` (`inquiry_id`, `supplier_id`, `version`),
  KEY `idx_quote_supplier` (`supplier_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='报价单（多版本）';

CREATE TABLE `quote_item` (
  `id`             BIGINT UNSIGNED NOT NULL,
  `quote_id`       BIGINT UNSIGNED NOT NULL,
  `demand_item_id` BIGINT UNSIGNED DEFAULT NULL,
  `material_name`  VARCHAR(255) NOT NULL,
  `spec`           VARCHAR(255) DEFAULT NULL,
  `unit_price`     DECIMAL(18,4) NOT NULL,
  `quantity`       DECIMAL(18,3) NOT NULL COMMENT '供应商可提供的数量',
  `line_total`     DECIMAL(18,4) NOT NULL,
  `available_qty`  DECIMAL(18,3) DEFAULT NULL COMMENT '库存可供',
  `in_stock`       TINYINT NOT NULL DEFAULT 1,
  `delivery_days`  INT DEFAULT NULL,
  `remark`         VARCHAR(500) DEFAULT NULL,
  `created_at`     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_quote_item_quote` (`quote_id`),
  KEY `idx_quote_item_demand_item` (`demand_item_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='报价明细';

-- ---------------------------------------------------------------------
-- 6. 评估与审批域（参考 RAG 的 evaluation_runs / agent_execution_logs /
--    vendor_comparisons / final_reports 改造；合并为 3 张）
-- ---------------------------------------------------------------------
CREATE TABLE `evaluation_run` (
  `id`          BIGINT UNSIGNED NOT NULL,
  `demand_id`   BIGINT UNSIGNED NOT NULL,
  `inquiry_id`  BIGINT UNSIGNED DEFAULT NULL,
  `thread_id`   VARCHAR(64) NOT NULL COMMENT 'LangGraph thread_id',
  `status`      VARCHAR(30) NOT NULL DEFAULT 'RUNNING'
                COMMENT 'RUNNING/WAITING_QUOTES/WAITING_HUMAN/COMPLETED/FAILED/NO_SUPPLIER/NEED_MANUAL/REJECTED',
  `token_usage` INT DEFAULT NULL,
  `error_code`  VARCHAR(50) DEFAULT NULL,
  `error_msg`   VARCHAR(500) DEFAULT NULL,
  `started_at`  DATETIME NOT NULL,
  `finished_at` DATETIME DEFAULT NULL,
  `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_run_thread` (`thread_id`),
  KEY `idx_run_demand` (`demand_id`),
  KEY `idx_run_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='一次评估运行（LangGraph 线程）';

CREATE TABLE `evaluation_score` (
  `id`               BIGINT UNSIGNED NOT NULL,
  `run_id`           BIGINT UNSIGNED NOT NULL,
  `supplier_id`      BIGINT UNSIGNED NOT NULL,
  `dimension`        VARCHAR(30) NOT NULL COMMENT 'price/qualification/delivery/quality/history/risk',
  `weight`           DECIMAL(5,2) NOT NULL,
  `score`            DECIMAL(5,2) NOT NULL,
  `reason`           VARCHAR(1000) DEFAULT NULL COMMENT '得分依据',
  `evidence`         JSON DEFAULT NULL COMMENT '引用来源：报价ID、资质ID、命中片段',
  `rating_snapshot`  JSON DEFAULT NULL COMMENT '评估时评级快照',
  `created_at`       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_score_run` (`run_id`),
  KEY `idx_score_run_supplier` (`run_id`, `supplier_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='评分明细';

CREATE TABLE `evaluation_result` (
  `id`                       BIGINT UNSIGNED NOT NULL,
  `run_id`                   BIGINT UNSIGNED NOT NULL,
  `demand_id`                BIGINT UNSIGNED NOT NULL,
  `recommended_supplier_id`  BIGINT UNSIGNED DEFAULT NULL,
  `ranking`                  JSON DEFAULT NULL COMMENT '[{supplierId, score, rank, reason}] 即替补顺序',
  `risk_flags`               JSON DEFAULT NULL,
  `report_md`                MEDIUMTEXT DEFAULT NULL COMMENT 'AI 比选报告（Markdown）',
  `report_json`              JSON DEFAULT NULL COMMENT '结构化报告（前端图表用）',
  `created_at`               DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`               DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_result_run` (`run_id`),
  KEY `idx_result_demand` (`demand_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='比选结论与报告';

CREATE TABLE `approval` (
  `id`          BIGINT UNSIGNED NOT NULL,
  `biz_type`    VARCHAR(20) NOT NULL COMMENT 'EVALUATION/PO',
  `biz_id`      BIGINT UNSIGNED NOT NULL COMMENT '评估 run_id 或 po_id',
  `status`      VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED',
  `approver_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '审批人（可空=待分配）',
  `comment`     VARCHAR(1000) DEFAULT NULL,
  `decided_at`  DATETIME DEFAULT NULL,
  `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_approval_biz` (`biz_type`, `biz_id`),
  KEY `idx_approval_status` (`status`),
  KEY `idx_approval_approver` (`approver_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='审批单';

CREATE TABLE `audit_log` (
  `id`            BIGINT UNSIGNED NOT NULL,
  `user_id`       BIGINT UNSIGNED DEFAULT NULL,
  `username`      VARCHAR(50) DEFAULT NULL,
  `action`        VARCHAR(50) NOT NULL COMMENT 'CREATE/UPDATE/DELETE/LOGIN/APPROVE/EXPIRE …',
  `resource_type` VARCHAR(50) NOT NULL COMMENT 'supplier/purchase_order/stock …',
  `resource_id`   VARCHAR(50) DEFAULT NULL,
  `detail`        JSON DEFAULT NULL,
  `ip`            VARCHAR(45) DEFAULT NULL,
  `created_at`    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_audit_resource` (`resource_type`, `resource_id`),
  KEY `idx_audit_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='操作审计';

CREATE TABLE `agent_execution_log` (
  `id`             BIGINT UNSIGNED NOT NULL,
  `run_id`         BIGINT UNSIGNED DEFAULT NULL,
  `agent_name`     VARCHAR(100) NOT NULL COMMENT '节点名，如 retrieve_suppliers',
  `status`         VARCHAR(20) NOT NULL COMMENT 'SUCCESS/FAILED/SKIPPED',
  `input_summary`  VARCHAR(2000) DEFAULT NULL,
  `output_summary` VARCHAR(2000) DEFAULT NULL,
  `duration_ms`    INT DEFAULT NULL,
  `error_msg`      VARCHAR(1000) DEFAULT NULL,
  `created_at`     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_agent_log_run` (`run_id`),
  KEY `idx_agent_log_agent` (`agent_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI 节点执行日志';

CREATE TABLE `agent_message` (
  `id`          BIGINT UNSIGNED NOT NULL,
  `run_id`      BIGINT UNSIGNED NOT NULL,
  `role`        VARCHAR(16) NOT NULL COMMENT 'USER/ASSISTANT',
  `intent`      VARCHAR(16) DEFAULT NULL COMMENT 'CONFIRM/SELECT/REJECT/INFO',
  `supplier_id` BIGINT UNSIGNED DEFAULT NULL,
  `content`     VARCHAR(2000) NOT NULL,
  `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_agent_msg_run` (`run_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI 采购 Agent 决策对话';

-- ---------------------------------------------------------------------
-- 7. 下单与履约域（新建；purchase_order / po_item 基础字段参考
--    procurement-app-be PurchaseOrder / PurchaseOrderItem 并扩展）
-- ---------------------------------------------------------------------
CREATE TABLE `warehouse` (
  `id`            BIGINT UNSIGNED NOT NULL,
  `code`          VARCHAR(30) NOT NULL,
  `name`          VARCHAR(100) NOT NULL,
  `address`       VARCHAR(500) NOT NULL,
  `contact_name`  VARCHAR(50) DEFAULT NULL,
  `contact_phone` VARCHAR(30) DEFAULT NULL,
  `status`        VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  `created_at`    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_warehouse_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='仓库档案';

CREATE TABLE `purchase_order` (
  `id`                BIGINT UNSIGNED NOT NULL,
  `po_no`             VARCHAR(30) NOT NULL COMMENT 'PO-yyyyMMdd-xxx',
  `supplier_id`       BIGINT UNSIGNED NOT NULL,
  `demand_id`         BIGINT UNSIGNED DEFAULT NULL,
  `evaluation_run_id` BIGINT UNSIGNED DEFAULT NULL,
  `source`            VARCHAR(20) NOT NULL DEFAULT 'SYSTEM' COMMENT 'SYSTEM/PHONE/MANUAL',
  `status`            VARCHAR(30) NOT NULL DEFAULT 'DRAFT'
                      COMMENT 'DRAFT/PENDING_APPROVAL/APPROVED/SENT/ACCEPTED/SHIPPED/PARTIALLY_RECEIVED/RECEIVED/CLOSED/REJECTED/EXPIRED/NEED_MANUAL',
  `total_amount`      DECIMAL(18,4) NOT NULL DEFAULT 0,
  `currency`          VARCHAR(10) NOT NULL DEFAULT 'CNY',
  `warehouse_id`      BIGINT UNSIGNED NOT NULL,
  `ship_to`           JSON NOT NULL COMMENT '收货地址快照：{name,phone,address}',
  `payment_terms`     VARCHAR(255) DEFAULT NULL,
  `expected_delivery_date` DATE DEFAULT NULL,
  `confirm_deadline`  DATETIME DEFAULT NULL COMMENT '供应商确认截止（默认 sent_at+12h）',
  `sent_at`           DATETIME DEFAULT NULL,
  `accepted_at`       DATETIME DEFAULT NULL,
  `rejected_at`       DATETIME DEFAULT NULL,
  `reject_reason`     VARCHAR(500) DEFAULT NULL,
  `expired_at`        DATETIME DEFAULT NULL,
  `closed_at`         DATETIME DEFAULT NULL,
  `close_reason`      VARCHAR(255) DEFAULT NULL,
  `previous_po_id`    BIGINT UNSIGNED DEFAULT NULL COMMENT '替补来源',
  `fallback_rank`     INT DEFAULT NULL COMMENT '在评估排名中的顺位',
  `remind_count`      INT NOT NULL DEFAULT 0 COMMENT '0 未提醒 1 已发提醒 2 已生成电话待办',
  `created_by`        BIGINT UNSIGNED NOT NULL,
  `created_at`        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`           TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_po_no` (`po_no`),
  KEY `idx_po_supplier` (`supplier_id`),
  KEY `idx_po_status_deadline` (`status`, `confirm_deadline`),
  KEY `idx_po_demand` (`demand_id`),
  KEY `idx_po_prev` (`previous_po_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='采购订单';

CREATE TABLE `po_item` (
  `id`             BIGINT UNSIGNED NOT NULL,
  `po_id`          BIGINT UNSIGNED NOT NULL,
  `line_no`        INT NOT NULL,
  `demand_item_id` BIGINT UNSIGNED DEFAULT NULL,
  `material_id`    BIGINT UNSIGNED DEFAULT NULL,
  `material_name`  VARCHAR(255) NOT NULL,
  `spec`           VARCHAR(255) DEFAULT NULL,
  `unit`           VARCHAR(20) DEFAULT '个',
  `quantity`       DECIMAL(18,3) NOT NULL,
  `unit_price`     DECIMAL(18,4) NOT NULL,
  `line_total`     DECIMAL(18,4) NOT NULL,
  `received_qty`   DECIMAL(18,3) NOT NULL DEFAULT 0 COMMENT '累计实收',
  `qualified_qty`  DECIMAL(18,3) NOT NULL DEFAULT 0 COMMENT '累计合格',
  `expected_date`  DATE DEFAULT NULL,
  `status`         VARCHAR(20) NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/PARTIAL/CLOSED',
  `created_at`     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_po_item_po` (`po_id`),
  KEY `idx_po_item_material` (`material_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='采购订单明细';

CREATE TABLE `po_receipt` (
  `id`         BIGINT UNSIGNED NOT NULL,
  `receipt_no` VARCHAR(30) NOT NULL COMMENT 'RCV-yyyyMMdd-xxx',
  `po_id`      BIGINT UNSIGNED NOT NULL,
  `arrival_at` DATETIME NOT NULL COMMENT '实际到货时间',
  `inspector_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '验收人',
  `status`     VARCHAR(20) NOT NULL DEFAULT 'CREATED'
               COMMENT 'CREATED/INSPECTING/PASSED/PARTIAL_PASS/REJECTED/STOCKED',
  `remark`     VARCHAR(500) DEFAULT NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_receipt_no` (`receipt_no`),
  KEY `idx_receipt_po` (`po_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='到货验收单';

CREATE TABLE `receipt_item` (
  `id`                 BIGINT UNSIGNED NOT NULL,
  `receipt_id`         BIGINT UNSIGNED NOT NULL,
  `po_item_id`         BIGINT UNSIGNED NOT NULL,
  `received_qty`       DECIMAL(18,3) NOT NULL COMMENT '实收',
  `qualified_qty`      DECIMAL(18,3) NOT NULL COMMENT '合格',
  `unqualified_qty`    DECIMAL(18,3) NOT NULL DEFAULT 0 COMMENT '不合格',
  `unqualified_reason` VARCHAR(255) DEFAULT NULL COMMENT '少发/破损/规格不符/其他',
  `created_at`         DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_receipt_item_receipt` (`receipt_id`),
  KEY `idx_receipt_item_po_item` (`po_item_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='到货验收明细';

CREATE TABLE `stock` (
  `id`           BIGINT UNSIGNED NOT NULL,
  `material_id`  BIGINT UNSIGNED NOT NULL,
  `warehouse_id` BIGINT UNSIGNED NOT NULL,
  `on_hand`      DECIMAL(18,3) NOT NULL DEFAULT 0 COMMENT '在库（合格可用）',
  `in_transit`   DECIMAL(18,3) NOT NULL DEFAULT 0 COMMENT '在途（已下单未到货）',
  `pending`      DECIMAL(18,3) NOT NULL DEFAULT 0 COMMENT '待检',
  `updated_at`   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_stock_material_wh` (`material_id`, `warehouse_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='库存结存';

CREATE TABLE `stock_movement` (
  `id`             BIGINT UNSIGNED NOT NULL,
  `material_id`    BIGINT UNSIGNED NOT NULL,
  `warehouse_id`   BIGINT UNSIGNED NOT NULL,
  `stock_bucket`   VARCHAR(10) NOT NULL COMMENT 'ON_HAND/IN_TRANSIT/PENDING',
  `biz_type`       VARCHAR(10) NOT NULL COMMENT 'IN/OUT/ADJUST',
  `source_type`    VARCHAR(30) NOT NULL COMMENT 'PO_RECEIPT/PO_SEND/PO_EXPIRE/RETURN/ISSUE/SCRAP/COUNT',
  `source_id`      BIGINT UNSIGNED DEFAULT NULL COMMENT '关联单据 ID',
  `qty_change`     DECIMAL(18,3) NOT NULL COMMENT '正数增 负数减',
  `balance_after`  DECIMAL(18,3) NOT NULL,
  `operator_id`    BIGINT UNSIGNED DEFAULT NULL,
  `remark`         VARCHAR(255) DEFAULT NULL,
  `created_at`     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_movement_material` (`material_id`, `created_at`),
  KEY `idx_movement_source` (`source_type`, `source_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='库存流水（权威）';

CREATE TABLE `notification_log` (
  `id`          BIGINT UNSIGNED NOT NULL,
  `biz_type`    VARCHAR(30) NOT NULL COMMENT 'INQUIRY_SEND/PO_SEND/PO_REMIND/PO_CLOSE',
  `biz_id`      BIGINT UNSIGNED NOT NULL,
  `channel`     VARCHAR(10) NOT NULL DEFAULT 'EMAIL',
  `recipient`   VARCHAR(100) NOT NULL,
  `template`    VARCHAR(50) NOT NULL,
  `subject`     VARCHAR(255) DEFAULT NULL,
  `status`      VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/SENT/FAILED',
  `retry_count` INT NOT NULL DEFAULT 0,
  `error_msg`   VARCHAR(500) DEFAULT NULL,
  `sent_at`     DATETIME DEFAULT NULL,
  `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_notify_biz` (`biz_type`, `biz_id`),
  KEY `idx_notify_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='通知发送记录';