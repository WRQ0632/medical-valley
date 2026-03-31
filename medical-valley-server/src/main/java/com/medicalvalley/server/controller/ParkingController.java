package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.modules.parking.ParkingSpaceItem;
import com.medicalvalley.server.modules.parking.ParkingUpsertRequest;
import com.medicalvalley.server.security.RequirePermission;
import com.medicalvalley.server.service.ParkingService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/parkings")
public class ParkingController {

    private final ParkingService parkingService;

    public ParkingController(ParkingService parkingService) {
        this.parkingService = parkingService;
    }

    @GetMapping
    @RequirePermission("parking:view")
    public ApiResponse<PageResponse<ParkingSpaceItem>> list(
        @RequestParam(required = false) String area,
        @RequestParam(required = false) String keyword
    ) {
        return ApiResponse.success(parkingService.listParking(area, keyword));
    }

    @GetMapping("/{id}")
    @RequirePermission("parking:view")
    public ApiResponse<ParkingSpaceItem> detail(@PathVariable long id) {
        return ApiResponse.success(parkingService.getParking(id));
    }

    @PostMapping
    @RequirePermission("parking:create")
    public ApiResponse<ParkingSpaceItem> create(@Valid @RequestBody ParkingUpsertRequest request) {
        return ApiResponse.success("创建成功", parkingService.createParking(request));
    }

    @PutMapping("/{id}")
    @RequirePermission("parking:update")
    public ApiResponse<ParkingSpaceItem> update(@PathVariable long id, @Valid @RequestBody ParkingUpsertRequest request) {
        return ApiResponse.success("更新成功", parkingService.updateParking(id, request));
    }

    @DeleteMapping("/{id}")
    @RequirePermission("parking:delete")
    public ApiResponse<Void> delete(@PathVariable long id) {
        parkingService.deleteParking(id);
        return ApiResponse.success("删除成功", null);
    }
}
