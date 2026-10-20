-- 界面标签统一：只更新约定的旧文案，不改变 type/code、状态或业务记录。
-- 不包含固定 USE。执行前由维护人员核实目标库；隔离合成样本验收不代表业务库已执行。
UPDATE mv_dict SET label = '水电维修' WHERE type = 'repair_type' AND code = 'water' AND label = '水管维修';
UPDATE mv_dict SET label = '设施建议' WHERE type = 'feedback_type' AND code = 'facility' AND label = '设施问题';
UPDATE mv_dict SET label = '已预留' WHERE type = 'space_status' AND code = 'reserved' AND label = '已预约';
UPDATE mv_dict SET label = '已预留' WHERE type = 'parking_status' AND code = 'reserved' AND label = '已预约';
UPDATE mv_dict SET label = '已到期' WHERE type = 'contract_status' AND code = 'expired' AND label = '已过期';
UPDATE mv_dict SET label = '已超时' WHERE type = 'repair_status' AND code = 'timeout' AND label = '超时';
