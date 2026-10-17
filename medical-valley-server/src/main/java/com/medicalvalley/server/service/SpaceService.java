package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageBounds;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.space.SpaceItem;
import com.medicalvalley.server.modules.space.SpaceUpsertRequest;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 场地管理服务
 * 提供园区场地的增删改查功能，包括场地与企业关联管理
 */
@Service
public class SpaceService {

    private final ParkQueryMapper parkQueryMapper;

    public SpaceService(ParkQueryMapper parkQueryMapper) {
        this.parkQueryMapper = parkQueryMapper;
    }

    /** 查询场地筛选器可用的楼宇选项。 */
    public List<String> listBuildingOptions() {
        return parkQueryMapper.listBuildingOptions();
    }

    /**
     * 分页查询场地列表
     *
     * @param building 楼栋筛选
     * @param keyword 搜索关键字（匹配场地编号、名称）
     * @param page 页码
     * @param pageSize 每页记录数
     * @return 分页后的场地列表
     */
    public PageResponse<SpaceItem> listSpaces(String building, String keyword, int page, int pageSize) {
        PageBounds.check(page, pageSize);
        int offset = (page - 1) * pageSize;
        List<SpaceItem> records = parkQueryMapper.listSpaces(building, keyword, offset, pageSize);
        long total = parkQueryMapper.countSpacesByFilter(building, keyword);
        return PageResponse.of(records, total, page, pageSize);
    }

    /**
     * 根据ID获取场地详情
     *
     * @param id 场地ID
     * @return 场地信息，不存在则返回null
     */
    public SpaceItem getSpace(long id) {
        return parkQueryMapper.getSpace(id);
    }

    /**
     * 创建新场地
     *
     * @param request 场地信息请求
     * @return 创建后的场地信息
     * @throws IllegalArgumentException 场地编号已存在或关联企业不存在时抛出
     */
    @Transactional
    public SpaceItem createSpace(SpaceUpsertRequest request) {
        validateSpaceCode(request.code(), null);
        Long enterpriseId = normalizeEnterpriseId(request.enterpriseId(), request.status());
        String enterpriseName = enterpriseId == null ? null : requireEnterpriseName(enterpriseId);
        long id = parkQueryMapper.nextSpaceId();
        parkQueryMapper.insertSpace(
            id, request.code().trim(), request.name().trim(), request.location().trim(),
            request.building().trim(), request.floor(), request.area(), request.capacity(),
            request.status().trim(), enterpriseId, enterpriseName
        );
        return parkQueryMapper.getSpace(id);
    }

    /**
     * 更新场地信息
     *
     * @param id 场地ID
     * @param request 新的场地信息
     * @return 更新后的场地信息
     * @throws IllegalArgumentException 场地不存在、编号已存在或关联企业不存在时抛出
     */
    @Transactional
    public SpaceItem updateSpace(long id, SpaceUpsertRequest request) {
        SpaceItem current = parkQueryMapper.getSpace(id);
        if (current == null) {
            throw new IllegalArgumentException("场地不存在");
        }
        validateSpaceCode(request.code(), id);
        Long enterpriseId = normalizeEnterpriseId(request.enterpriseId(), request.status());
        String enterpriseName = enterpriseId == null ? null : requireEnterpriseName(enterpriseId);
        parkQueryMapper.updateSpace(
            id, request.code().trim(), request.name().trim(), request.location().trim(),
            request.building().trim(), request.floor(), request.area(), request.capacity(),
            request.status().trim(), enterpriseId, enterpriseName
        );
        return parkQueryMapper.getSpace(id);
    }

    /**
     * 删除场地
     *
     * @param id 场地ID
     * @throws IllegalArgumentException 场地不存在时抛出
     */
    @Transactional
    public void deleteSpace(long id) {
        SpaceItem current = parkQueryMapper.getSpace(id);
        if (current == null) {
            throw new IllegalArgumentException("场地不存在");
        }
        parkQueryMapper.deleteSpace(id);
    }

    /**
     * 验证场地编号唯一性
     */
    private void validateSpaceCode(String code, Long excludeId) {
        if (parkQueryMapper.countSpaceByCode(code.trim(), excludeId) > 0) {
            throw new IllegalArgumentException("场地编号已存在");
        }
    }

    /**
     * 获取企业名称
     */
    private String requireEnterpriseName(long enterpriseId) {
        String enterpriseName = parkQueryMapper.findEnterpriseNameById(enterpriseId);
        if (enterpriseName == null || enterpriseName.isBlank()) {
            throw new IllegalArgumentException("关联企业不存在");
        }
        return enterpriseName;
    }

    /**
     * 根据场地状态规范化企业ID
     * 当状态为reserved或in-use时，必须关联企业
     */
    private Long normalizeEnterpriseId(Long enterpriseId, String status) {
        if ("reserved".equalsIgnoreCase(status) || "in-use".equalsIgnoreCase(status)) {
            if (enterpriseId == null || enterpriseId <= 0) {
                throw new IllegalArgumentException("当前状态必须选择关联企业");
            }
            return enterpriseId;
        }
        return null;
    }
}
