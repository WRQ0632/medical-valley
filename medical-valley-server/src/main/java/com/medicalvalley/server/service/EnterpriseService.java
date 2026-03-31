package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.enterprise.EnterpriseItem;
import com.medicalvalley.server.modules.enterprise.EnterpriseUpsertRequest;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EnterpriseService {

    private final ParkQueryMapper parkQueryMapper;

    public EnterpriseService(ParkQueryMapper parkQueryMapper) {
        this.parkQueryMapper = parkQueryMapper;
    }

    public PageResponse<EnterpriseItem> listEnterprises(String keyword, String status, int page, int pageSize) {
        int offset = (page - 1) * pageSize;
        List<EnterpriseItem> records = parkQueryMapper.listEnterprises(keyword, status, offset, pageSize);
        long total = parkQueryMapper.countEnterprisesByFilter(keyword, status);
        return PageResponse.of(records, total, page, pageSize);
    }

    public EnterpriseItem getEnterprise(long id) {
        return parkQueryMapper.getEnterprise(id);
    }

    @Transactional
    public EnterpriseItem createEnterprise(EnterpriseUpsertRequest request) {
        validateEnterpriseName(request.name(), null);
        long id = parkQueryMapper.nextEnterpriseId();
        EnterpriseItem enterpriseItem = new EnterpriseItem(
            id,
            request.name().trim(),
            request.industry().trim(),
            request.scale().trim(),
            request.scaleValue(),
            request.contact().trim(),
            request.phone().trim(),
            request.status().trim(),
            request.entryDate().trim()
        );
        parkQueryMapper.insertEnterprise(enterpriseItem);
        return parkQueryMapper.getEnterprise(id);
    }

    @Transactional
    public EnterpriseItem updateEnterprise(long id, EnterpriseUpsertRequest request) {
        EnterpriseItem current = parkQueryMapper.getEnterprise(id);
        if (current == null) {
            throw new IllegalArgumentException("企业不存在");
        }
        validateEnterpriseName(request.name(), id);
        EnterpriseItem enterpriseItem = new EnterpriseItem(
            id,
            request.name().trim(),
            request.industry().trim(),
            request.scale().trim(),
            request.scaleValue(),
            request.contact().trim(),
            request.phone().trim(),
            request.status().trim(),
            request.entryDate().trim()
        );
        parkQueryMapper.updateEnterprise(enterpriseItem);
        return parkQueryMapper.getEnterprise(id);
    }

    @Transactional
    public void deleteEnterprise(long id) {
        EnterpriseItem current = parkQueryMapper.getEnterprise(id);
        if (current == null) {
            throw new IllegalArgumentException("企业不存在");
        }
        int contractCount = parkQueryMapper.countContractsByEnterpriseId(id);
        int spaceCount = parkQueryMapper.countSpacesByEnterpriseId(id);
        int parkingCount = parkQueryMapper.countParkingByEnterpriseId(id);
        if (contractCount > 0 || spaceCount > 0 || parkingCount > 0) {
            throw new IllegalArgumentException("该企业存在关联合同、场地或车位数据，不能直接删除");
        }
        parkQueryMapper.deleteEnterprise(id);
    }

    private void validateEnterpriseName(String enterpriseName, Long excludeId) {
        if (parkQueryMapper.countEnterpriseByName(enterpriseName.trim(), excludeId) > 0) {
            throw new IllegalArgumentException("企业名称已存在");
        }
    }
}
