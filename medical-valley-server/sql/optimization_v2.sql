-- 数据库优化脚本 v2

-- 1. 为 mv_contract 添加复合索引
ALTER TABLE mv_contract ADD INDEX idx_contract_enterprise_status (enterprise_id, status);

-- 2. 创建数据字典表
CREATE TABLE IF NOT EXISTS mv_dict (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    type VARCHAR(32) NOT NULL COMMENT '字典类型',
    code VARCHAR(32) NOT NULL COMMENT '字典编码',
    label VARCHAR(64) NOT NULL COMMENT '字典标签',
    sort_order INT DEFAULT 0 COMMENT '排序',
    status VARCHAR(16) DEFAULT 'active' COMMENT '状态',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_mv_dict_type_code (type, code),
    KEY idx_mv_dict_type (type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='数据字典表';

-- 3. 初始化数据字典
INSERT INTO mv_dict (type, code, label, sort_order) VALUES
-- 企业规模
('enterprise_scale', 'small', '50人以下', 1),
('enterprise_scale', 'medium', '50-200人', 2),
('enterprise_scale', 'large', '200-500人', 3),
('enterprise_scale', 'xlarge', '500人以上', 4),
-- 企业状态
('enterprise_status', 'active', '正常', 1),
('enterprise_status', 'pending', '待审核', 2),
('enterprise_status', 'expired', '已过期', 3),
('enterprise_status', 'disabled', '已禁用', 4),
-- 合同类型
('contract_type', 'lease', '租赁合同', 1),
('contract_type', 'service', '服务合同', 2),
('contract_type', 'management', '管理合同', 3),
('contract_type', 'other', '其他合同', 4),
-- 合同状态
('contract_status', 'active', '生效中', 1),
('contract_status', 'expiring', '即将到期', 2),
('contract_status', 'expired', '已到期', 3),
-- 场地状态
('space_status', 'available', '可用', 1),
('space_status', 'reserved', '已预订', 2),
('space_status', 'in-use', '使用中', 3),
('space_status', 'maintenance', '维护中', 4),
-- 车位状态
('parking_status', 'idle', '空闲', 1),
('parking_status', 'occupied', '占用', 2),
('parking_status', 'reserved', '预留', 3),
-- 报修类型
('repair_type', 'water', '水管维修', 1),
('repair_type', 'ac', '空调维修', 2),
('repair_type', 'fire', '消防维修', 3),
('repair_type', 'access', '门禁维修', 4),
-- 报修状态
('repair_status', 'pending', '待处理', 1),
('repair_status', 'processing', '处理中', 2),
('repair_status', 'completed', '已完成', 3),
('repair_status', 'timeout', '超时', 4),
-- 公告类型
('notice_type', 'park', '园区公告', 1),
('notice_type', 'activity', '活动通知', 2),
('notice_type', 'system', '系统公告', 3),
('notice_type', 'tips', '温馨提示', 4),
-- 公告状态
('notice_status', 'draft', '草稿', 1),
('notice_status', 'published', '已发布', 2),
('notice_status', 'offline', '已下线', 3),
-- 反馈类型
('feedback_type', 'facility', '设施问题', 1),
('feedback_type', 'service', '服务投诉', 2),
('feedback_type', 'feature', '功能建议', 3),
('feedback_type', 'other', '其他', 4),
-- 反馈状态
('feedback_status', 'pending', '待处理', 1),
('feedback_status', 'processing', '处理中', 2),
('feedback_status', 'replied', '已回复', 3),
('feedback_status', 'closed', '已关闭', 4),
-- 申请状态
('apply_status', 'pending', '待审核', 1),
('apply_status', 'processing', '审核中', 2),
('apply_status', 'approved', '已通过', 3),
('apply_status', 'rejected', '已拒绝', 4),
-- 管理员角色
('admin_role', 'super', '超级管理员', 1),
('admin_role', 'park', '园区管理员', 2),
('admin_role', 'property', '物业管理员', 3),
-- 管理员状态
('admin_status', 'enabled', '启用', 1),
('admin_status', 'disabled', '禁用', 2);
