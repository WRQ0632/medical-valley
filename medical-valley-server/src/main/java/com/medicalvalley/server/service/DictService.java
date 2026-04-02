package com.medicalvalley.server.service;

import com.medicalvalley.server.modules.dict.DictItem;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 数据字典服务
 * 提供系统数据字典的查询功能，支持按类型分组获取字典项
 */
@Service
public class DictService {

    private final ParkQueryMapper parkQueryMapper;

    public DictService(ParkQueryMapper parkQueryMapper) {
        this.parkQueryMapper = parkQueryMapper;
    }

    /**
     * 获取所有字典项
     *
     * @return 所有字典项列表
     */
    public List<DictItem> getAllDicts() {
        return parkQueryMapper.listAllDicts();
    }

    /**
     * 根据类型获取字典项
     *
     * @param type 字典类型
     * @return 该类型下的所有字典项
     */
    public List<DictItem> getDictsByType(String type) {
        return parkQueryMapper.listDictsByType(type);
    }

    /**
     * 获取所有字典项并按类型分组
     * 返回一个映射表，key为字典类型，value为该类型下的字典项列表
     * 适用于一次性缓存所有字典数据的场景
     *
     * @return 类型到字典项列表的映射
     */
    public Map<String, List<DictItem>> getAllDictsGrouped() {
        return parkQueryMapper.listAllDicts().stream()
            .collect(Collectors.groupingBy(DictItem::type));
    }
}
