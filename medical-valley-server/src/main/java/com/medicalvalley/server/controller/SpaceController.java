package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.modules.space.SpaceItem;
import com.medicalvalley.server.modules.space.SpaceUpsertRequest;
import com.medicalvalley.server.security.RequirePermission;
import com.medicalvalley.server.service.SpaceService;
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
@RequestMapping("/api/spaces")
public class SpaceController {

    private final SpaceService spaceService;

    public SpaceController(SpaceService spaceService) {
        this.spaceService = spaceService;
    }

    @GetMapping
    @RequirePermission("space:view")
    public ApiResponse<PageResponse<SpaceItem>> list(
        @RequestParam(required = false) String building,
        @RequestParam(required = false) String keyword
    ) {
        return ApiResponse.success(spaceService.listSpaces(building, keyword));
    }

    @GetMapping("/{id}")
    @RequirePermission("space:view")
    public ApiResponse<SpaceItem> detail(@PathVariable long id) {
        return ApiResponse.success(spaceService.getSpace(id));
    }

    @PostMapping
    @RequirePermission("space:create")
    public ApiResponse<SpaceItem> create(@Valid @RequestBody SpaceUpsertRequest request) {
        return ApiResponse.success("创建成功", spaceService.createSpace(request));
    }

    @PutMapping("/{id}")
    @RequirePermission("space:update")
    public ApiResponse<SpaceItem> update(@PathVariable long id, @Valid @RequestBody SpaceUpsertRequest request) {
        return ApiResponse.success("更新成功", spaceService.updateSpace(id, request));
    }

    @DeleteMapping("/{id}")
    @RequirePermission("space:delete")
    public ApiResponse<Void> delete(@PathVariable long id) {
        spaceService.deleteSpace(id);
        return ApiResponse.success("删除成功", null);
    }
}
