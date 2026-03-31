package com.medicalvalley.server.service;

import com.medicalvalley.server.modules.dict.DictItem;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class DictService {

    private final ParkQueryMapper parkQueryMapper;

    public DictService(ParkQueryMapper parkQueryMapper) {
        this.parkQueryMapper = parkQueryMapper;
    }

    public List<DictItem> getAllDicts() {
        return parkQueryMapper.listAllDicts();
    }

    public List<DictItem> getDictsByType(String type) {
        return parkQueryMapper.listDictsByType(type);
    }

    /**
     * Returns a map of type -> List<DictItem> for all dicts.
     * Useful for caching all dicts at once.
     */
    public Map<String, List<DictItem>> getAllDictsGrouped() {
        return parkQueryMapper.listAllDicts().stream()
            .collect(Collectors.groupingBy(DictItem::type));
    }
}
