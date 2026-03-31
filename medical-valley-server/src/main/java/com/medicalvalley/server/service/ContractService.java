package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.contract.ContractItem;
import com.medicalvalley.server.modules.contract.ContractUpsertRequest;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContractService {

    private final ParkQueryMapper parkQueryMapper;

    public ContractService(ParkQueryMapper parkQueryMapper) {
        this.parkQueryMapper = parkQueryMapper;
    }

    public PageResponse<ContractItem> listContracts(String keyword, String status, String type) {
        return PageResponse.of(parkQueryMapper.listContracts(keyword, status, type));
    }

    public ContractItem getContract(long id) {
        return parkQueryMapper.getContract(id);
    }

    @Transactional
    public ContractItem createContract(ContractUpsertRequest request) {
        validateContractNo(request.contractNo(), null);
        String enterpriseName = requireEnterpriseName(request.enterpriseId());
        long id = parkQueryMapper.nextContractId();
        parkQueryMapper.insertContract(
            id, request.contractNo().trim(), request.enterpriseId(), enterpriseName,
            request.contractType().trim(), request.signingDate().trim(),
            request.expireDate().trim(), request.status().trim(), request.amount()
        );
        return parkQueryMapper.getContract(id);
    }

    @Transactional
    public ContractItem updateContract(long id, ContractUpsertRequest request) {
        ContractItem current = parkQueryMapper.getContract(id);
        if (current == null) {
            throw new IllegalArgumentException("合同不存在");
        }
        validateContractNo(request.contractNo(), id);
        String enterpriseName = requireEnterpriseName(request.enterpriseId());
        parkQueryMapper.updateContract(
            id, request.contractNo().trim(), request.enterpriseId(), enterpriseName,
            request.contractType().trim(), request.signingDate().trim(),
            request.expireDate().trim(), request.status().trim(), request.amount()
        );
        return parkQueryMapper.getContract(id);
    }

    @Transactional
    public void deleteContract(long id) {
        ContractItem current = parkQueryMapper.getContract(id);
        if (current == null) {
            throw new IllegalArgumentException("合同不存在");
        }
        parkQueryMapper.deleteContract(id);
    }

    private void validateContractNo(String contractNo, Long excludeId) {
        if (parkQueryMapper.countContractByNo(contractNo.trim(), excludeId) > 0) {
            throw new IllegalArgumentException("合同编号已存在");
        }
    }

    private String requireEnterpriseName(long enterpriseId) {
        String enterpriseName = parkQueryMapper.findEnterpriseNameById(enterpriseId);
        if (enterpriseName == null || enterpriseName.isBlank()) {
            throw new IllegalArgumentException("关联企业不存在");
        }
        return enterpriseName;
    }
}
