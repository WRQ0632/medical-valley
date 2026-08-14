package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.repair.RepairItem;
import com.medicalvalley.server.modules.repair.RepairStatsResponse;
import com.medicalvalley.server.modules.repair.RepairStatusCount;
import com.medicalvalley.server.modules.repair.RepairUpsertRequest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 报修管理服务
 * 提供设施报修记录的增删改查功能，支持按类型、状态筛选
 */
@Service
public class RepairService {

    private final ParkQueryMapper parkQueryMapper;

    public RepairService(ParkQueryMapper parkQueryMapper) {
        this.parkQueryMapper = parkQueryMapper;
    }

    /**
     * 分页查询报修记录列表
     *
     * @param keyword 搜索关键字
     * @param status 报修状态筛选（pending/processing/completed等）
     * @param type 报修类型筛选（水电/空调/消防/门禁/其他）
     * @param page 页码
     * @param pageSize 每页记录数
     * @return 分页后的报修记录列表
     */
    public PageResponse<RepairItem> listRepairs(String keyword, String status, String type, int page, int pageSize) {
        int offset = (page - 1) * pageSize;
        List<RepairItem> records = parkQueryMapper.listRepairs(keyword, status, type, offset, pageSize);
        long total = parkQueryMapper.countRepairsByFilter(keyword, status, type);
        return PageResponse.of(records, total, page, pageSize);
    }

    /**
     * 根据ID获取报修详情
     *
     * @param id 报修ID
     * @return 报修记录，不存在则返回null
     */
    public RepairItem getRepair(long id) {
        return parkQueryMapper.getRepair(id);
    }

    /**
     * 创建新的报修记录
     * 自动生成报修编号，格式为：BX + 日期时间 + 序号
     *
     * @param request 报修信息请求
     * @return 创建后的报修记录
     */
    @Transactional
    public RepairItem createRepair(RepairUpsertRequest request) {
        long id = parkQueryMapper.nextRepairId();
        String repairNo = "BX" + request.submitTime().replace("-", "").replace(":", "").replace(" ", "").substring(0, 8) + String.format("%04d", id);
        parkQueryMapper.insertRepair(
            id, repairNo, request.type().trim(), request.content().trim(),
            request.reporter().trim(), request.phone().trim(), request.submitTime().trim(),
            request.status().trim(), blankToNull(request.handler()), request.progress() == null ? 0 : request.progress(),
            blankToNull(request.enterpriseName()), request.enterpriseId()
        );
        return parkQueryMapper.getRepair(id);
    }

    /**
     * 更新报修记录
     *
     * @param id 报修ID
     * @param request 新的报修信息
     * @return 更新后的报修记录
     * @throws IllegalArgumentException 报修记录不存在时抛出
     */
    @Transactional
    public RepairItem updateRepair(long id, RepairUpsertRequest request) {
        RepairItem current = parkQueryMapper.getRepair(id);
        if (current == null) {
            throw new IllegalArgumentException("报修记录不存在");
        }
        parkQueryMapper.updateRepair(
            id, request.type().trim(), request.content().trim(),
            request.reporter().trim(), request.phone().trim(), request.submitTime().trim(),
            request.status().trim(), blankToNull(request.handler()), request.progress() == null ? 0 : request.progress()
        );
        return parkQueryMapper.getRepair(id);
    }

    /**
     * 删除报修记录
     *
     * @param id 报修ID
     * @throws IllegalArgumentException 报修记录不存在时抛出
     */
    @Transactional
    public void deleteRepair(long id) {
        RepairItem current = parkQueryMapper.getRepair(id);
        if (current == null) {
            throw new IllegalArgumentException("报修记录不存在");
        }
        parkQueryMapper.deleteRepair(id);
    }

    /**
     * 获取报修工单统计
     * 工单表无完成时间字段，无法计算真实完成时效，
     * 因此以各状态工单数量、处理中平均进度和完成率作为统计指标
     *
     * @return 报修工单统计数据
     */
    public RepairStatsResponse getRepairStats() {
        Map<String, Long> countByStatus = new HashMap<>();
        for (RepairStatusCount row : parkQueryMapper.countRepairsByStatus()) {
            countByStatus.put(row.status(), row.count());
        }
        int pendingCount = countByStatus.getOrDefault("pending", 0L).intValue();
        int processingCount = countByStatus.getOrDefault("processing", 0L).intValue();
        int completedCount = countByStatus.getOrDefault("completed", 0L).intValue();
        int timeoutCount = countByStatus.getOrDefault("timeout", 0L).intValue();
        int totalCount = pendingCount + processingCount + completedCount + timeoutCount;
        Double avgProgress = parkQueryMapper.avgProcessingRepairProgress();
        int completionRate = totalCount == 0 ? 0 : Math.round(completedCount * 100.0f / totalCount);
        return new RepairStatsResponse(
            pendingCount,
            processingCount,
            completedCount,
            timeoutCount,
            avgProgress == null ? 0 : (int) Math.round(avgProgress),
            completionRate
        );
    }

    /**
     * 将空白字符串转换为null
     */
    private String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
