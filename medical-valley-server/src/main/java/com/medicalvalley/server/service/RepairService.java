package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageBounds;
import com.medicalvalley.server.common.ResourceConflictException;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.repair.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 报修管理：管理端写入、工单流转、处理轨迹与全量时效。
 * 写入事务同时保存工单、revision和事件；企业端入口另在SettlementService校验归属。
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
        PageBounds.check(page, pageSize);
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
     * 自动生成报修编号：BX + 申报日期(yyyyMMdd) + 至少四位发号器ID。
     * 仅写入初始待处理工单和created事件；接口入口应使用带身份与幂等检查的创建方法。
     *
     * @param request 报修信息请求
     * @return 创建后的报修记录
     */
    @Transactional
    public RepairItem createRepair(RepairUpsertRequest request) {
        validate(request);
        if (!"pending".equals(request.status().trim()) || progress(request) != 0) throw new IllegalArgumentException("新工单必须为待处理且进度为 0");
        long id = parkQueryMapper.nextRepairId();
        String repairNo = "BX" + request.submitTime().replace("-", "").replace(":", "").replace(" ", "").substring(0, 8) + String.format("%04d", id);
        parkQueryMapper.insertRepair(
            id, repairNo, request.type().trim(), request.content().trim(),
            request.reporter().trim(), request.phone().trim(), request.submitTime().trim(),
            request.status().trim(), blankToNull(request.handler()), request.progress() == null ? 0 : request.progress(),
            blankToNull(request.enterpriseName()), request.enterpriseId()
        );
        parkQueryMapper.recordRepairEvent(id,"created",null,null,null,actorName());
        return parkQueryMapper.getRepair(id);
    }

    /** 管理端先锁定有效账号，再以认证域、账号ID与UUID请求ID读取/保存提交凭证。
     * 相同请求ID和规范化内容返回首次响应，不重复创建；内容不同返回冲突。
     * 凭证、工单与created事件在当前事务内一起提交，不依赖前端防连点。
     */
    @Transactional
    public RepairItem createManagedRepair(RepairUpsertRequest request) {
        var context = com.medicalvalley.server.security.UserContext.getCurrentUser();
        if (!(context instanceof com.medicalvalley.server.modules.auth.AuthUser actor) || actor.userId() == null) throw new SecurityException("请重新登录");
        var current = parkQueryMapper.lockEnabledAdmin(actor.userId());
        if (current == null || !current.permissions().contains("repair:create")) throw new SecurityException("无权创建工单");
        String requestId;
        try {
            if (request.requestId() == null || request.requestId().length() != 36) throw new IllegalArgumentException();
            requestId = java.util.UUID.fromString(request.requestId()).toString();
        } catch (IllegalArgumentException invalid) { throw new IllegalArgumentException("新建工单必须传入 UUID 请求 ID"); }
        validate(request);
        var json = new com.fasterxml.jackson.databind.ObjectMapper();
        try {
            byte[] normalized = json.writeValueAsBytes(java.util.Arrays.asList(blankToNull(request.enterpriseName()),request.enterpriseId(),
                request.type().trim(),request.content().trim(),request.reporter().trim(),request.phone().trim(),request.submitTime().trim(),
                request.status().trim(),blankToNull(request.handler()),progress(request)));
            String hash = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(normalized));
            var previous = parkQueryMapper.repairSubmission("park",current.userId(),requestId);
            if (previous != null) {
                if (!hash.equals(previous.requestHash())) throw new ResourceConflictException("同一报修请求 ID 不能用于不同内容，请确认后创建新请求");
                return json.readValue(previous.responseJson(),RepairItem.class);
            }
            RepairItem result = createRepair(request);
            parkQueryMapper.saveRepairSubmission("park",current.userId(),requestId,hash,json.writeValueAsString(result));
            return result;
        } catch (com.fasterxml.jackson.core.JsonProcessingException | java.security.NoSuchAlgorithmException error) {
            throw new IllegalStateException("报修提交凭证处理失败",error);
        }
    }

    /**
     * 在工单行锁内校验expectedRevision及状态流转，再同时写工单与轨迹。
     * 即使内容未改变也先检查revision；当前版本的无变化保存不递增修订号、不写事件。
     *
     * @param id 报修ID
     * @param request 新的报修信息
     * @return 更新后的报修记录
     * @throws IllegalArgumentException 报修记录不存在时抛出
     */
    @Transactional
    public RepairItem updateRepair(long id, RepairUpsertRequest request) {
        validate(request);
        RepairItem current = parkQueryMapper.lockRepair(id);
        if (current == null) {
            throw new IllegalArgumentException("报修记录不存在");
        }
        if (request.expectedRevision() == null || request.expectedRevision() != current.revision()) {
            throw new ResourceConflictException("工单已被修改或超时，请刷新后重新打开表单");
        }
        if (!request.submitTime().trim().equals(current.submitTime())) throw new IllegalArgumentException("提交时间不可修改");
        String next = request.status().trim();
        var allowed = switch (current.status()) {
            case "pending" -> java.util.Set.of("pending", "processing", "completed");
            case "processing" -> java.util.Set.of("processing", "completed");
            case "timeout" -> java.util.Set.of("timeout", "processing", "completed");
            case "completed" -> java.util.Set.of("completed");
            default -> throw new IllegalArgumentException("工单状态异常，请联系管理员");
        };
        if (!allowed.contains(next)) throw new IllegalArgumentException("不允许该状态流转；超时只能由定时任务产生，已完成工单不能退回");
        if (("processing".equals(next) || "completed".equals(next)) && blankToNull(request.handler()) == null) {
            throw new IllegalArgumentException("处理中或已完成工单必须填写处理人");
        }
        if ("pending".equals(next) && progress(request) != 0) throw new IllegalArgumentException("待处理工单进度必须为 0");
        if ("processing".equals(next) && progress(request) >= 100) throw new IllegalArgumentException("处理中进度必须小于 100，请完成工单");
        if ("completed".equals(next) && progress(request) != 100) throw new IllegalArgumentException("已完成工单进度必须为 100");
        if (current.type().equals(request.type().trim()) && current.content().equals(request.content().trim())
                && current.reporter().equals(request.reporter().trim()) && current.phone().equals(request.phone().trim())
                && current.status().equals(next) && java.util.Objects.equals(blankToNull(current.handler()),blankToNull(request.handler()))
                && current.progress() == progress(request)) return current;
        parkQueryMapper.updateRepair(
            id, request.type().trim(), request.content().trim(),
            request.reporter().trim(), request.phone().trim(), request.submitTime().trim(),
            request.status().trim(), blankToNull(request.handler()), request.progress() == null ? 0 : request.progress()
        );
        parkQueryMapper.recordRepairEvent(id,"updated",current.status(),current.handler(),current.progress(),actorName());
        return parkQueryMapper.getRepair(id);
    }

    /** 在同一事务内读取当前工单、实际时间与按revision倒序的最近100条轨迹。
     * 本方法不自行授权；调用方必须先完成管理权限或企业归属检查。
     */
    @Transactional(readOnly=true)
    public RepairHistory getRepairHistory(long id) {
        var timing = parkQueryMapper.repairTiming(id);
        if (timing == null) throw new IllegalArgumentException("报修记录不存在或无权访问");
        return new RepairHistory(parkQueryMapper.getRepair(id), timing, parkQueryMapper.repairEvents(id));
    }

    /** 无锁发现候选，再按id升序逐条取主键锁并复核超期状态，同事务写入timeout、revision和事件。
     * 不用次索引范围锁扫描，避免与人工先锁主键再更新提交时间的顺序反向。
     * 超期仍按申报submit_time计算；不等同于从received_at计算的真实时效。
     * 正常调度须显式开启作业；方法本身不负责检查作业开关。
     */
    @Transactional
    public int timeoutRepairOrders(int hours) {
        if (hours <= 0) throw new IllegalArgumentException("超时阈值必须为正数");
        int count = 0;
        for (long id : parkQueryMapper.overdueRepairIds(hours)) {
            var current = parkQueryMapper.lockOverdueRepair(id, hours);
            if (current == null || parkQueryMapper.markRepairTimeout(id) != 1) continue;
            parkQueryMapper.recordRepairEvent(current.id(),"timeout",current.status(),current.handler(),current.progress(),"系统");
            count++;
        }
        return count;
    }

    private String actorName() {
        Object actor = com.medicalvalley.server.security.UserContext.getCurrentUser();
        if (actor instanceof com.medicalvalley.server.modules.auth.AuthUser user) return user.name();
        if (actor instanceof com.medicalvalley.server.modules.settlement.SettlementAuthUser) return "企业用户";
        return null;
    }

    /**
     * 锁定并删除报修记录；关联事件由外键级联删除，不作为删除后保留的审计档案。
     *
     * @param id 报修ID
     * @throws IllegalArgumentException 报修记录不存在时抛出
     */
    @Transactional
    public void deleteRepair(long id) {
        RepairItem current = parkQueryMapper.lockRepair(id);
        if (current == null) {
            throw new IllegalArgumentException("报修记录不存在");
        }
        parkQueryMapper.deleteRepair(id);
    }

    /**
     * 获取报修工单统计
     * 统计覆盖全部工单，不跟随列表筛选；完成率是状态占比，不能解释为SLA达标率。
     * 实际时效仅计两端时间已记录且非负的样本，完成样本还要求completed；历史数据不补造。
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
            completionRate,
            parkQueryMapper.repairTimingStats()
        );
    }

    private int progress(RepairUpsertRequest request) { return request.progress() == null ? 0 : request.progress(); }

    private void validate(RepairUpsertRequest request) {
        requireText(request.type(), 16, "报修类型");
        if (!java.util.Set.of("water","ac","fire","access","other").contains(request.type().trim())) throw new IllegalArgumentException("不支持的报修类型");
        requireText(request.content(),255,"报修内容"); requireText(request.reporter(),32,"报修人");
        if (request.phone() == null || !request.phone().trim().matches("1[0-9]{10}")) throw new IllegalArgumentException("联系电话格式不正确");
        requireText(request.status(),16,"状态");
        if (!java.util.Set.of("pending","processing","completed","timeout").contains(request.status().trim())) throw new IllegalArgumentException("不支持的工单状态");
        if (progress(request) < 0 || progress(request) > 100) throw new IllegalArgumentException("进度必须在 0～100 之间");
        if (request.handler() != null && request.handler().trim().length() > 32) throw new IllegalArgumentException("处理人不能超过 32 字符");
        try {
            java.time.LocalDateTime.parse(request.submitTime().trim(), java.time.format.DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm")
                .withResolverStyle(java.time.format.ResolverStyle.STRICT));
        } catch (RuntimeException invalid) { throw new IllegalArgumentException("提交时间格式须为 YYYY-MM-DD HH:mm"); }
    }
    private void requireText(String value, int maximum, String label) {
        if (value == null || value.isBlank() || value.trim().length() > maximum) throw new IllegalArgumentException(label+"不能为空且不能超过 "+maximum+" 字符");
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
