-- 字典表：统一管理系统中的状态、类型等枚举值
CREATE TABLE IF NOT EXISTS mv_dict (
    type VARCHAR(32) NOT NULL,
    code VARCHAR(32) NOT NULL,
    label VARCHAR(64) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    PRIMARY KEY (type, code),
    KEY idx_mv_dict_type (type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 入驻申请状态
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('apply_status', 'pending', '待审核', 1),
('apply_status', 'processing', '审核中', 2),
('apply_status', 'approved', '已通过', 3),
('apply_status', 'rejected', '已拒绝', 4);

-- 场地状态
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('space_status', 'available', '可用', 1),
('space_status', 'reserved', '已预约', 2),
('space_status', 'in-use', '使用中', 3),
('space_status', 'maintenance', '维护中', 4);

-- 合同状态
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('contract_status', 'active', '生效中', 1),
('contract_status', 'expiring', '即将到期', 2),
('contract_status', 'expired', '已过期', 3);

-- 合同类型
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('contract_type', 'lease', '租赁合同', 1),
('contract_type', 'service', '服务合同', 2),
('contract_type', 'management', '管理合同', 3),
('contract_type', 'other', '其他', 4);

-- 报修类型
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('repair_type', 'water', '水管维修', 1),
('repair_type', 'ac', '空调维修', 2),
('repair_type', 'fire', '消防维修', 3),
('repair_type', 'access', '门禁维修', 4);

-- 报修状态
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('repair_status', 'pending', '待处理', 1),
('repair_status', 'processing', '处理中', 2),
('repair_status', 'completed', '已完成', 3),
('repair_status', 'timeout', '超时', 4);

-- 公告状态
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('notice_status', 'published', '已发布', 1),
('notice_status', 'draft', '草稿', 2),
('notice_status', 'offline', '已下线', 3);

-- 公告类型
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('notice_type', 'park', '园区通知', 1),
('notice_type', 'activity', '活动公告', 2),
('notice_type', 'system', '系统公告', 3),
('notice_type', 'tips', '温馨提示', 4);

-- 反馈状态
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('feedback_status', 'pending', '待处理', 1),
('feedback_status', 'processing', '处理中', 2),
('feedback_status', 'replied', '已回复', 3),
('feedback_status', 'closed', '已关闭', 4);

-- 反馈类型
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('feedback_type', 'facility', '设施问题', 1),
('feedback_type', 'service', '服务投诉', 2),
('feedback_type', 'feature', '功能建议', 3),
('feedback_type', 'other', '其他', 4);

-- 车位状态
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('parking_status', 'occupied', '已占用', 1),
('parking_status', 'idle', '空闲', 2),
('parking_status', 'reserved', '已预约', 3);

-- 企业状态
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
('enterprise_status', 'active', '正常', 1),
('enterprise_status', 'pending', '待入驻', 2),
('enterprise_status', 'expired', '已到期', 3);
