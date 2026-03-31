package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.parking.ParkingSpaceItem;
import com.medicalvalley.server.modules.parking.ParkingUpsertRequest;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ParkingService {

    private final ParkQueryMapper parkQueryMapper;

    public ParkingService(ParkQueryMapper parkQueryMapper) {
        this.parkQueryMapper = parkQueryMapper;
    }

    public PageResponse<ParkingSpaceItem> listParking(String area, String keyword) {
        return PageResponse.of(parkQueryMapper.listParking(area, keyword));
    }

    public ParkingSpaceItem getParking(long id) {
        return parkQueryMapper.getParking(id);
    }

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

    @Transactional
    public void deleteParking(long id) {
        ParkingSpaceItem current = parkQueryMapper.getParking(id);
        if (current == null) {
            throw new IllegalArgumentException("车位不存在");
        }
        parkQueryMapper.deleteParking(id);
    }

    private void validateParkingSpaceNo(String spaceNo, Long excludeId) {
        if (parkQueryMapper.countParkingBySpaceNo(spaceNo.trim(), excludeId) > 0) {
            throw new IllegalArgumentException("车位编号已存在");
        }
    }

    private String requireEnterpriseName(long enterpriseId) {
        String enterpriseName = parkQueryMapper.findEnterpriseNameById(enterpriseId);
        if (enterpriseName == null || enterpriseName.isBlank()) {
            throw new IllegalArgumentException("关联企业不存在");
        }
        return enterpriseName;
    }

    private String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
