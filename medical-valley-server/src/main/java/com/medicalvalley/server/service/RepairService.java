package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.repair.RepairItem;
import com.medicalvalley.server.modules.repair.RepairUpsertRequest;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RepairService {

    private final ParkQueryMapper parkQueryMapper;

    public RepairService(ParkQueryMapper parkQueryMapper) {
        this.parkQueryMapper = parkQueryMapper;
    }

    public PageResponse<RepairItem> listRepairs(String keyword, String status, String type) {
        return PageResponse.of(parkQueryMapper.listRepairs(keyword, status, type));
    }

    public RepairItem getRepair(long id) {
        return parkQueryMapper.getRepair(id);
    }

    @Transactional
    public RepairItem createRepair(RepairUpsertRequest request) {
        long id = parkQueryMapper.nextRepairId();
        String repairNo = "BX" + request.submitTime().replace("-", "").replace(":", "").replace(" ", "").substring(0, 8) + String.format("%04d", id);
        parkQueryMapper.insertRepair(
            id, repairNo, request.type().trim(), request.content().trim(),
            request.reporter().trim(), request.phone().trim(), request.submitTime().trim(),
            request.status().trim(), blankToNull(request.handler()), request.progress() == null ? 0 : request.progress()
        );
        return parkQueryMapper.getRepair(id);
    }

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

    @Transactional
    public void deleteRepair(long id) {
        RepairItem current = parkQueryMapper.getRepair(id);
        if (current == null) {
            throw new IllegalArgumentException("报修记录不存在");
        }
        parkQueryMapper.deleteRepair(id);
    }

    private String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
