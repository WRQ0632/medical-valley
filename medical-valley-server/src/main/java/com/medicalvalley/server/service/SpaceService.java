package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.space.SpaceItem;
import com.medicalvalley.server.modules.space.SpaceUpsertRequest;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SpaceService {

    private final ParkQueryMapper parkQueryMapper;

    public SpaceService(ParkQueryMapper parkQueryMapper) {
        this.parkQueryMapper = parkQueryMapper;
    }

    public PageResponse<SpaceItem> listSpaces(String building, String keyword) {
        return PageResponse.of(parkQueryMapper.listSpaces(building, keyword));
    }

    public SpaceItem getSpace(long id) {
        return parkQueryMapper.getSpace(id);
    }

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

    @Transactional
    public void deleteSpace(long id) {
        SpaceItem current = parkQueryMapper.getSpace(id);
        if (current == null) {
            throw new IllegalArgumentException("场地不存在");
        }
        parkQueryMapper.deleteSpace(id);
    }

    private void validateSpaceCode(String code, Long excludeId) {
        if (parkQueryMapper.countSpaceByCode(code.trim(), excludeId) > 0) {
            throw new IllegalArgumentException("场地编号已存在");
        }
    }

    private String requireEnterpriseName(long enterpriseId) {
        String enterpriseName = parkQueryMapper.findEnterpriseNameById(enterpriseId);
        if (enterpriseName == null || enterpriseName.isBlank()) {
            throw new IllegalArgumentException("关联企业不存在");
        }
        return enterpriseName;
    }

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
