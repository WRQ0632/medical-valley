package com.medicalvalley.server.modules.parking;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

/** 批量关联或解除车位所属企业。 */
public record ParkingBatchAssignmentRequest(
    @NotEmpty(message = "请选择至少一个车位")
    @Size(max = 100, message = "每次最多分配 100 个车位")
    List<@NotNull @Positive Long> ids,
    @Positive(message = "企业 ID 不合法") Long enterpriseId
) {}
