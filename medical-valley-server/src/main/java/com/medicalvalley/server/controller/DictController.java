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

/**
 * 数据字典控制器
 * 提供系统数据字典的查询接口，支持按类型获取字典项或获取所有字典分组数据
 *
 * @author Medical Valley
 */
@RestController
@RequestMapping("/api/dicts")
public class DictController {

    private final DictService dictService;

    public DictController(DictService dictService) {
        this.dictService = dictService;
    }

    /**
     * 获取所有字典数据
     * 以Map形式返回按类型分组的所有字典项
     *
     * @return ApiResponse 包含所有字典数据，key为字典类型，value为该类型下的字典项列表
     */
    @GetMapping
    public ApiResponse<Map<String, List<DictItem>>> allDicts() {
        return ApiResponse.success(dictService.getAllDictsGrouped());
    }

    /**
     * 根据类型获取字典项
     * 查询指定类型的字典数据
     *
     * @param type 字典类型标识
     * @return ApiResponse 包含指定类型的字典项列表
     */
    @GetMapping("/{type}")
    public ApiResponse<List<DictItem>> dictsByType(@PathVariable String type) {
        return ApiResponse.success(dictService.getDictsByType(type));
    }
}
