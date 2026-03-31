package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.modules.dict.DictItem;
import com.medicalvalley.server.service.DictService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/dicts")
public class DictController {

    private final DictService dictService;

    public DictController(DictService dictService) {
        this.dictService = dictService;
    }

    @GetMapping
    public ApiResponse<Map<String, List<DictItem>>> allDicts() {
        return ApiResponse.success(dictService.getAllDictsGrouped());
    }

    @GetMapping("/{type}")
    public ApiResponse<List<DictItem>> dictsByType(@PathVariable String type) {
        return ApiResponse.success(dictService.getDictsByType(type));
    }
}
