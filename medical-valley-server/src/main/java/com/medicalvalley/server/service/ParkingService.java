package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageBounds;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.parking.ParkingSpaceItem;
import com.medicalvalley.server.modules.parking.ParkingUpsertRequest;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 车位管理服务
 * 提供园区停车位的增删改查功能，包括车位与企业关联管理
 */
@Service
public class ParkingService {

    private final ParkQueryMapper parkQueryMapper;

    public ParkingService(ParkQueryMapper parkQueryMapper) {
        this.parkQueryMapper = parkQueryMapper;
    }

    /**
     * 分页查询车位列表
     *
     * @param area 区域筛选
     * @param keyword 搜索关键字（匹配车位编号、车牌号）
     * @param page 页码
     * @param pageSize 每页记录数
     * @return 分页后的车位列表
     */
    public PageResponse<ParkingSpaceItem> listParking(String area, String keyword, int page, int pageSize) {
        PageBounds.check(page, pageSize);
        int offset = (page - 1) * pageSize;
        List<ParkingSpaceItem> records = parkQueryMapper.listParking(area, keyword, offset, pageSize);
        long total = parkQueryMapper.countParkingByFilter(area, keyword);
        return PageResponse.of(records, total, page, pageSize);
    }

    /**
     * 根据ID获取车位详情
     *
     * @param id 车位ID
     * @return 车位信息，不存在则返回null
     */
    public ParkingSpaceItem getParking(long id) {
        return parkQueryMapper.getParking(id);
    }

    /**
     * 创建新车位
     *
     * @param request 车位信息请求
     * @return 创建后的车位信息
     * @throws IllegalArgumentException 车位编号已存在或关联企业不存在时抛出
     */
    @Transactional
    public ParkingSpaceItem createParking(ParkingUpsertRequest request) {
        validateParkingSpaceNo(request.spaceNo(), null);
        Long enterpriseId = request.enterpriseId();
        String enterpriseName = enterpriseId == null ? null : requireEnterpriseName(enterpriseId);
        String plateNo = blankToNull(request.plate());
        String ownerName = blankToNull(request.ownerName());
        long id = parkQueryMapper.nextParkingId();
        parkQueryMapper.insertParking(
            id, request.spaceNo().trim(), request.location().trim(), request.areaCode().trim(),
            plateNo, enterpriseId, enterpriseName, ownerName, request.status().trim()
        );
        return parkQueryMapper.getParking(id);
    }

    /**
     * 更新车位信息
     *
     * @param id 车位ID
     * @param request 新的车位信息
     * @return 更新后的车位信息
     * @throws IllegalArgumentException 车位不存在、编号已存在或关联企业不存在时抛出
     */
    @Transactional
    public ParkingSpaceItem updateParking(long id, ParkingUpsertRequest request) {
        ParkingSpaceItem current = parkQueryMapper.getParking(id);
        if (current == null) {
            throw new IllegalArgumentException("车位不存在");
        }
        validateParkingSpaceNo(request.spaceNo(), id);
        Long enterpriseId = request.enterpriseId();
        String enterpriseName = enterpriseId == null ? null : requireEnterpriseName(enterpriseId);
        String plateNo = blankToNull(request.plate());
        String ownerName = blankToNull(request.ownerName());
        parkQueryMapper.updateParking(
            id, request.spaceNo().trim(), request.location().trim(), request.areaCode().trim(),
            plateNo, enterpriseId, enterpriseName, ownerName, request.status().trim()
        );
        return parkQueryMapper.getParking(id);
    }

    /**
     * 删除车位
     *
     * @param id 车位ID
     * @throws IllegalArgumentException 车位不存在时抛出
     */
    @Transactional
    public void deleteParking(long id) {
        ParkingSpaceItem current = parkQueryMapper.getParking(id);
        if (current == null) {
            throw new IllegalArgumentException("车位不存在");
        }
        parkQueryMapper.deleteParking(id);
    }

    /**
     * 验证车位编号唯一性
     */
    private void validateParkingSpaceNo(String spaceNo, Long excludeId) {
        if (parkQueryMapper.countParkingBySpaceNo(spaceNo.trim(), excludeId) > 0) {
            throw new IllegalArgumentException("车位编号已存在");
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
     * 将空白字符串转换为null
     */
    private String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
