-- =====================================================================
-- 链枢 · 初始化种子数据（可重复执行）
-- 管理员账号由 backend 的 DataInitializer 首次启动时用 BCrypt 生成写入
-- =====================================================================
USE `linkshu`;

-- ---------- 角色 ----------
INSERT IGNORE INTO `sys_role` (`id`, `code`, `name`, `description`) VALUES
  (1, 'ADMIN',               '管理员',   '全部权限，含供应商审核、权限管理'),
  (2, 'PROCUREMENT_MANAGER', '采购经理', '需求、询价、评估、下单、到货确认'),
  (3, 'BUYER',               '采购员',   '需求创建、询价、评估查看、电话单代录'),
  (4, 'APPROVER',            '审批人',   'HITL 确认、PO 审批、替补确认'),
  (5, 'WAREHOUSE',           '仓管员',   '到货登记、验收、库存查看与调整');

-- ---------- 权限点 ----------
INSERT IGNORE INTO `sys_permission` (`id`, `code`, `name`) VALUES
  (1,  'supplier:read',    '查看供应商'),
  (2,  'supplier:apply',   '供应商注册申请'),
  (3,  'supplier:audit',   '审核供应商'),
  (4,  'supplier:update',  '维护供应商'),
  (5,  'demand:create',    '创建需求'),
  (6,  'demand:read',      '查看需求'),
  (7,  'inquiry:create',   '发起询价'),
  (8,  'evaluation:run',   '启动 AI 评估'),
  (9,  'evaluation:confirm','人工确认比选结论'),
  (10, 'po:create',        '创建/代录采购订单'),
  (11, 'po:send',          '发送采购订单'),
  (12, 'receipt:confirm',  '到货确认入库'),
  (13, 'stock:view',       '查看库存'),
  (14, 'stock:adjust',     '库存调整'),
  (15, 'audit:view',       '查看审计日志');

-- ---------- 角色-权限 ----------
INSERT IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES
  -- ADMIN：全部
  (1,1,1),(2,1,2),(3,1,3),(4,1,4),(5,1,5),(6,1,6),(7,1,7),(8,1,8),(9,1,9),(10,1,10),
  (11,1,11),(12,1,12),(13,1,13),(14,1,14),(15,1,15),
  -- PROCUREMENT_MANAGER
  (21,2,1),(22,2,4),(23,2,5),(24,2,6),(25,2,7),(26,2,8),(27,2,9),(28,2,10),(29,2,11),
  (30,2,12),(31,2,13),(32,2,15),
  -- BUYER
  (41,3,1),(42,3,5),(43,3,6),(44,3,7),(45,3,10),(46,3,11),(47,3,13),
  -- APPROVER
  (51,4,1),(52,4,6),(53,4,9),(54,4,15),
  -- WAREHOUSE
  (61,5,1),(62,5,6),(63,5,12),(64,5,13),(65,5,14);

-- ---------- 品类字典 ----------
INSERT IGNORE INTO `category` (`id`, `parent_id`, `code`, `name`, `level`, `sort`) VALUES
  (1,  0, 'FASTENER',   '紧固件', 1, 1),
  (2,  0, 'STEEL',      '钢材',   1, 2),
  (3,  0, 'ELECTRICAL', '电气',   1, 3),
  (11, 1, 'BOLT',       '螺栓',   2, 1),
  (12, 1, 'NUT',        '螺母',   2, 2),
  (13, 2, 'PLATE',      '钢板',   2, 1),
  (14, 2, 'SECTION',    '型钢',   2, 2),
  (15, 3, 'CABLE',      '电缆',   2, 1),
  (16, 3, 'SWITCH',     '开关',   2, 2);

-- ---------- 物料主档 ----------
INSERT IGNORE INTO `material` (`id`, `code`, `name`, `spec`, `category_id`, `unit`) VALUES
  (1001, 'M-1042', '304不锈钢螺栓',  'M10×50',        11, '个'),
  (1002, 'M-2001', '六角螺母',        'M10',            12, '个'),
  (1003, 'M-3001', '冷轧钢板',        '1.5mm×1250',     13, '吨'),
  (1004, 'M-3002', 'Q235槽钢',        '10#',            14, '吨'),
  (1005, 'M-4001', 'YJV电缆',         '3×95',           15, '米'),
  (1006, 'M-4002', '塑壳断路器',      '250A',           16, '台');

-- ---------- 仓库 ----------
INSERT IGNORE INTO `warehouse` (`id`, `code`, `name`, `address`, `contact_name`, `contact_phone`) VALUES
  (1, 'WH-CD01', '成都一号仓', '四川省成都市龙泉驿区经开区南二路 1 号', '张仓管', '13800000001');

-- ---------- 示例供应商（演示用，ACTIVE，NEW 标签） ----------
INSERT IGNORE INTO `supplier`
  (`id`, `code`, `name`, `unified_credit_code`, `scale`, `province`, `city`, `address`,
   `contact_name`, `contact_phone`, `contact_email`, `status`, `source`, `rating_total`, `rating_tag`, `approved_at`) VALUES
  (2001, 'SUP-0001', '成都恒鑫紧固件有限公司',   '91510100MA61T00001', 'SMALL',  '四川', '成都', '成都市新都区工业东区 8 号',   '李经理', '13800001001', 'sales@hengxin-demo.com',  'ACTIVE', 'APPLY', 18.0, 'NEW', NOW()),
  (2002, 'SUP-0002', '重庆渝钢物资有限公司',     '91500000MA61T00002', 'MEDIUM', '重庆', '重庆', '重庆市九龙坡区钢材市场 B12', '王经理', '13800001002', 'sales@yugang-demo.com',   'ACTIVE', 'APPLY', 22.0, 'NEW', NOW()),
  (2003, 'SUP-0003', '苏州精工五金有限公司',     '91320500MA61T00003', 'MEDIUM', '江苏', '苏州', '苏州市吴中区甪直镇 6 号',     '陈经理', '13800001003', 'sales@jinggong-demo.com', 'ACTIVE', 'APPLY', 18.0, 'NEW', NOW()),
  (2004, 'SUP-0004', '广东粤电电气科技有限公司', '91440000MA61T00004', 'LARGE',  '广东', '广州', '广州市白云区太和镇 18 号',    '刘经理', '13800001004', 'sales@yuedian-demo.com',  'ACTIVE', 'APPLY', 25.0, 'NEW', NOW()),
  (2005, 'SUP-0005', '西安秦川金属材料有限公司', '91610000MA61T00005', 'SMALL',  '陕西', '西安', '西安市未央区建材北路 22 号',  '赵经理', '13800001005', 'sales@qinchuan-demo.com', 'ACTIVE', 'APPLY', 18.0, 'NEW', NOW());

-- 示例：供应商 2001 的可供品类（螺栓）
INSERT IGNORE INTO `supplier_product`
  (`id`, `supplier_id`, `category_id`, `material_name`, `spec`, `capacity`, `moq`, `unit`, `ref_price`, `lead_time_days`) VALUES
  (3001, 2001, 11, '304不锈钢螺栓', 'M8~M16', '50万件/月', 5000, '个', 2.40, 7),
  (3002, 2002, 13, '冷轧钢板',       '1.0~3.0mm', '2000吨/月', 5,   '吨', 4200.00, 10),
  (3003, 2003, 11, '304不锈钢螺栓',  'M6~M20', '80万件/月', 3000, '个', 2.55, 5),
  (3004, 2004, 15, 'YJV电缆',        '3×95', '10万米/月', 100, '米', 268.00, 12),
  (3005, 2005, 13, 'Q235槽钢',       '8#~20#', '1500吨/月', 3, '吨', 3950.00, 8);

-- 示例：供应商 2001 的资质（已通过）
INSERT IGNORE INTO `supplier_qualification`
  (`id`, `supplier_id`, `qual_type`, `cert_no`, `issuer`, `valid_from`, `valid_until`, `verify_status`, `verified_at`) VALUES
  (4001, 2001, 'BUSINESS_LICENSE', '91510100MA61T00001', '成都市市场监督管理局', '2019-03-01', '2039-03-01', 'PASSED', NOW()),
  (4002, 2001, 'ISO9001', 'ISO-9001-2023-0001', '中国质量认证中心', '2023-06-01', '2027-06-01', 'PASSED', NOW());

-- 示例：供应商 2001 的评级（仅资质分，冷启动）
INSERT IGNORE INTO `supplier_rating`
  (`id`, `supplier_id`, `qualification_score`, `performance_score`, `total_score`, `tag`, `detail`, `calculated_at`) VALUES
  (5001, 2001, 100.00, NULL, 100.00, 'NEW', JSON_OBJECT('qualification', JSON_OBJECT('docs', 40, 'validity', 20, 'consistency', 20, 'catalog', 20)), NOW());

-- ---------- 示例需求单 ----------
INSERT IGNORE INTO `procurement_demand`
  (`id`, `demand_no`, `title`, `raw_text`, `structured`, `status`, `delivery_address`, `expected_delivery_date`, `requested_by`) VALUES
  (6001, 'REQ-20261218-001', '304不锈钢螺栓采购', '需要 10000 个 304 不锈钢螺栓，规格 M10×50，15 天内到货',
   JSON_OBJECT('items', JSON_ARRAY(JSON_OBJECT('materialName','304不锈钢螺栓','spec','M10×50','quantity',10000,'unit','个')),
               'expectedDeliveryDays', 15),
   'DRAFT', '四川省成都市龙泉驿区经开区南二路 1 号', '2027-01-02', 1);

INSERT IGNORE INTO `demand_item`
  (`id`, `demand_id`, `line_no`, `material_id`, `material_code`, `material_name`, `spec`, `quantity`, `unit`, `expected_delivery_date`) VALUES
  (6101, 6001, 1, 1001, 'M-1042', '304不锈钢螺栓', 'M10×50', 10000, '个', '2027-01-02');