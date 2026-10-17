package com.medicalvalley.server.mapper;

import com.medicalvalley.server.modules.space.SpaceItem;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 园区场地查询。
 */
public interface SpaceQueries {

    /**
     * 分页查询场地列表。
     * @param building 楼栋筛选
     * @param keyword 关键词（名称、位置、编号）
     * @param offset 偏移量
     * @param pageSize 每页大小
     * @return 场地列表
     */
    @Select({
        "<script>",
        "SELECT",
        "  id,",
        "  code,",
        "  name,",
        "  location,",
        "  building,",
        "  floor_no AS floor,",
        "  area,",
        "  capacity,",
        "  status,",
        "  enterprise_id AS enterpriseId,",
        "  enterprise_name AS enterprise",
        "FROM mv_space",
        "<where>",
        "  <if test='building != null and building != \"\" and building != \"all\"'>",
        "    AND building = #{building}",
        "  </if>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (name LIKE CONCAT('%', #{keyword}, '%')",
        "      OR location LIKE CONCAT('%', #{keyword}, '%')",
        "      OR code LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "</where>",
        "ORDER BY building, floor_no, code",
        "LIMIT #{offset}, #{pageSize}",
        "</script>"
    })
    List<SpaceItem> listSpaces(@Param("building") String building, @Param("keyword") String keyword,
                               @Param("offset") int offset, @Param("pageSize") int pageSize);

    /**
     * 根据筛选条件统计场地数量。
     * @param building 楼栋筛选
     * @param keyword 关键词（名称、位置、编号）
     * @return 符合条件的场地数量
     */
    @Select({
        "<script>",
        "SELECT COUNT(*) FROM mv_space",
        "<where>",
        "  <if test='building != null and building != \"\" and building != \"all\"'>",
        "    AND building = #{building}",
        "  </if>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (name LIKE CONCAT('%', #{keyword}, '%')",
        "      OR location LIKE CONCAT('%', #{keyword}, '%')",
        "      OR code LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "</where>",
        "</script>"
    })
    long countSpacesByFilter(@Param("building") String building, @Param("keyword") String keyword);

    /** 返回当前已使用的楼栋名称，供管理页面动态构造筛选项。 */
    @Select("SELECT DISTINCT building FROM mv_space WHERE TRIM(building) <> '' ORDER BY building")
    List<String> listBuildingOptions();

    /**
     * 根据ID获取场地详情。
     * @param id 场地ID
     * @return 场地信息
     */
    @Select("""
        SELECT
          id,
          code,
          name,
          location,
          building,
          floor_no AS floor,
          area,
          capacity,
          status,
          enterprise_id AS enterpriseId,
          enterprise_name AS enterprise
        FROM mv_space
        WHERE id = #{id}
        """)
    SpaceItem getSpace(@Param("id") long id);

    /**
     * 插入场地记录。
     * @return 插入行数
     */
    @Insert("""
        INSERT INTO mv_space (
          id, code, name, location, building, floor_no, area, capacity, status, enterprise_id, enterprise_name
        ) VALUES (
          #{id}, #{code}, #{name}, #{location}, #{building}, #{floor}, #{area}, #{capacity}, #{status}, #{enterpriseId}, #{enterpriseName}
        )
        """)
    int insertSpace(
        @Param("id") long id,
        @Param("code") String code,
        @Param("name") String name,
        @Param("location") String location,
        @Param("building") String building,
        @Param("floor") int floor,
        @Param("area") int area,
        @Param("capacity") int capacity,
        @Param("status") String status,
        @Param("enterpriseId") Long enterpriseId,
        @Param("enterpriseName") String enterpriseName
    );

    @Update("""
        UPDATE mv_space
        SET code = #{code},
            name = #{name},
            location = #{location},
            building = #{building},
            floor_no = #{floor},
            area = #{area},
            capacity = #{capacity},
            status = #{status},
            enterprise_id = #{enterpriseId},
            enterprise_name = #{enterpriseName}
        WHERE id = #{id}
        """)
    int updateSpace(
        @Param("id") long id,
        @Param("code") String code,
        @Param("name") String name,
        @Param("location") String location,
        @Param("building") String building,
        @Param("floor") int floor,
        @Param("area") int area,
        @Param("capacity") int capacity,
        @Param("status") String status,
        @Param("enterpriseId") Long enterpriseId,
        @Param("enterpriseName") String enterpriseName
    );

    @Delete("DELETE FROM mv_space WHERE id = #{id}")
    int deleteSpace(@Param("id") long id);
}
