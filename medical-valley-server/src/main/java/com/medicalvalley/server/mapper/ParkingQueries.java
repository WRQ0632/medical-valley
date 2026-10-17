package com.medicalvalley.server.mapper;

import com.medicalvalley.server.modules.parking.ParkingSpaceItem;
import java.util.List;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 园区车位查询。
 */
public interface ParkingQueries {

    /**
     * 分页查询车位列表。
     * @param area 区域筛选
     * @param keyword 关键词（车位编号、车牌号、车主姓名）
     * @param offset 偏移量
     * @param pageSize 每页大小
     * @return 车位列表
     */
    @Select({
        "<script>",
        "SELECT",
        "  id,",
        "  space_no AS spaceNo,",
        "  location,",
        "  area_code AS areaCode,",
        "  IFNULL(plate_no, '-') AS plate,",
        "  enterprise_id AS enterpriseId,",
        "  IFNULL(enterprise_name, '-') AS enterprise,",
        "  IFNULL(owner_name, '-') AS ownerName,",
        "  status,",
        "  IFNULL(DATE_FORMAT(entry_time, '%Y-%m-%d %H:%i:%s'), '-') AS entryTime",
        "FROM mv_parking_space",
        "<where>",
        "  <if test='area != null and area != \"\" and area != \"all\"'>",
        "    AND area_code = #{area}",
        "  </if>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (space_no LIKE CONCAT('%', #{keyword}, '%')",
        "      OR IFNULL(plate_no, '') LIKE CONCAT('%', #{keyword}, '%')",
        "      OR IFNULL(owner_name, '') LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "</where>",
        "ORDER BY area_code, space_no",
        "LIMIT #{offset}, #{pageSize}",
        "</script>"
    })
    List<ParkingSpaceItem> listParking(@Param("area") String area, @Param("keyword") String keyword,
                                       @Param("offset") int offset, @Param("pageSize") int pageSize);

    /** 返回当前已使用的停车区域代码，供管理页面动态构造筛选项。 */
    @Select("SELECT DISTINCT area_code FROM mv_parking_space WHERE TRIM(area_code) <> '' ORDER BY area_code")
    List<String> listParkingAreaOptions();

    /**
     * 根据筛选条件统计车位数量。
     * @param area 区域筛选
     * @param keyword 关键词（车位编号、车牌号、车主姓名）
     * @return 符合条件的车位数量
     */
    @Select({
        "<script>",
        "SELECT COUNT(*) FROM mv_parking_space",
        "<where>",
        "  <if test='area != null and area != \"\" and area != \"all\"'>",
        "    AND area_code = #{area}",
        "  </if>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (space_no LIKE CONCAT('%', #{keyword}, '%')",
        "      OR IFNULL(plate_no, '') LIKE CONCAT('%', #{keyword}, '%')",
        "      OR IFNULL(owner_name, '') LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "</where>",
        "</script>"
    })
    long countParkingByFilter(@Param("area") String area, @Param("keyword") String keyword);

    /**
     * 根据ID获取车位详情。
     * @param id 车位ID
     * @return 车位信息
     */
    @Select("""
        SELECT
          id,
          space_no AS spaceNo,
          location,
          area_code AS areaCode,
          IFNULL(plate_no, '-') AS plate,
          enterprise_id AS enterpriseId,
          IFNULL(enterprise_name, '-') AS enterprise,
          IFNULL(owner_name, '-') AS ownerName,
          status,
          IFNULL(DATE_FORMAT(entry_time, '%Y-%m-%d %H:%i:%s'), '-') AS entryTime
        FROM mv_parking_space
        WHERE id = #{id}
        """)
    ParkingSpaceItem getParking(@Param("id") long id);

    /**
     * 统计指定车位编号的数量（排除指定ID）。
     * @param spaceNo 车位编号
     * @param excludeId 排除的车位ID
     * @return 车位数量
     */
    @Select("""
        SELECT COUNT(*) FROM mv_parking_space
        WHERE space_no = #{spaceNo}
          AND (#{excludeId} IS NULL OR id <> #{excludeId})
        """)
    int countParkingBySpaceNo(@Param("spaceNo") String spaceNo, @Param("excludeId") Long excludeId);

    /**
     * 插入车位记录。
     * @return 插入行数
     */
    @Insert("""
        INSERT INTO mv_parking_space (
          id, space_no, location, area_code, plate_no, enterprise_id, enterprise_name, owner_name, status
        ) VALUES (
          #{id}, #{spaceNo}, #{location}, #{areaCode}, #{plateNo}, #{enterpriseId}, #{enterpriseName}, #{ownerName}, #{status}
        )
        """)
    int insertParking(
        @Param("id") long id,
        @Param("spaceNo") String spaceNo,
        @Param("location") String location,
        @Param("areaCode") String areaCode,
        @Param("plateNo") String plateNo,
        @Param("enterpriseId") Long enterpriseId,
        @Param("enterpriseName") String enterpriseName,
        @Param("ownerName") String ownerName,
        @Param("status") String status
    );

    /**
     * 更新车位信息。
     * @return 更新行数
     */
    @Update("""
        UPDATE mv_parking_space
        SET space_no = #{spaceNo},
            location = #{location},
            area_code = #{areaCode},
            plate_no = #{plateNo},
            enterprise_id = #{enterpriseId},
            enterprise_name = #{enterpriseName},
            owner_name = #{ownerName},
            status = #{status}
        WHERE id = #{id}
        """)
    int updateParking(
        @Param("id") long id,
        @Param("spaceNo") String spaceNo,
        @Param("location") String location,
        @Param("areaCode") String areaCode,
        @Param("plateNo") String plateNo,
        @Param("enterpriseId") Long enterpriseId,
        @Param("enterpriseName") String enterpriseName,
        @Param("ownerName") String ownerName,
        @Param("status") String status
    );

    @Select({
        "<script>",
        "SELECT id FROM mv_parking_space WHERE id IN",
        "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>",
        "ORDER BY id FOR UPDATE",
        "</script>"
    })
    @Options(useCache = false, flushCache = Options.FlushCachePolicy.TRUE)
    List<Long> lockParkingIdsForAssignment(@Param("ids") List<Long> ids);

    @Update({
        "<script>",
        "UPDATE mv_parking_space",
        "SET enterprise_id = #{enterpriseId}, enterprise_name = #{enterpriseName}",
        "WHERE id IN",
        "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>",
        "</script>"
    })
    int updateParkingEnterprise(@Param("ids") List<Long> ids, @Param("enterpriseId") Long enterpriseId,
                                @Param("enterpriseName") String enterpriseName);

    /**
     * 删除车位记录。
     * @param id 车位ID
     * @return 删除行数
     */
    @Delete("DELETE FROM mv_parking_space WHERE id = #{id}")
    int deleteParking(@Param("id") long id);
}
