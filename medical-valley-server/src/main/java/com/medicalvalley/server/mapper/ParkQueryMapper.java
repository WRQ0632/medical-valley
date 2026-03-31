package com.medicalvalley.server.mapper;

import com.medicalvalley.server.modules.admin.AdminItem;
import com.medicalvalley.server.modules.apply.ApplyItem;
import com.medicalvalley.server.modules.auth.AdminAuthRecord;
import com.medicalvalley.server.modules.contract.ContractItem;
import com.medicalvalley.server.modules.enterprise.EnterpriseItem;
import com.medicalvalley.server.modules.feedback.FeedbackItem;
import com.medicalvalley.server.modules.notice.NoticeItem;
import com.medicalvalley.server.modules.parking.ParkingSpaceItem;
import com.medicalvalley.server.modules.repair.RepairItem;
import com.medicalvalley.server.modules.settlement.EnterpriseUserItem;
import com.medicalvalley.server.modules.space.SpaceItem;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ParkQueryMapper {

    @Select("SELECT COALESCE(MAX(id), 0) + 1 FROM mv_notice")
    long nextNoticeId();

    @Select("SELECT COALESCE(MAX(id), 0) + 1 FROM mv_admin_user")
    long nextAdminId();

    @Select("SELECT COALESCE(MAX(CAST(RIGHT(id, 4) AS UNSIGNED)), 0) + 1 FROM mv_feedback")
    long nextFeedbackSequence();

    @Select("SELECT COALESCE(MAX(id), 0) + 1 FROM mv_apply_record")
    long nextApplyId();

    @Select("SELECT COALESCE(MAX(id), 0) + 1 FROM mv_repair_order")
    long nextRepairId();

    @Select("SELECT COALESCE(MAX(id), 0) + 1 FROM mv_space")
    long nextSpaceId();

    @Select("SELECT COALESCE(MAX(id), 0) + 1 FROM mv_enterprise")
    long nextEnterpriseId();

    @Select("""
        SELECT
          id,
          account,
          login_password AS passwordHash,
          name,
          role_code AS role,
          department,
          status
        FROM mv_admin_user
        WHERE account = #{account}
        LIMIT 1
        """)
    AdminAuthRecord findAdminAuthByAccount(@Param("account") String account);

    @Update("UPDATE mv_admin_user SET last_login = NOW() WHERE id = #{id}")
    int updateAdminLastLogin(@Param("id") long id);

    @Select("""
        SELECT COUNT(*) FROM mv_admin_user
        WHERE account = #{account}
          AND (#{excludeId} IS NULL OR id <> #{excludeId})
        """)
    int countAdminByAccount(@Param("account") String account, @Param("excludeId") Long excludeId);

    @Select("""
        SELECT COUNT(*) FROM mv_enterprise
        WHERE name = #{name}
          AND (#{excludeId} IS NULL OR id <> #{excludeId})
        """)
    int countEnterpriseByName(@Param("name") String name, @Param("excludeId") Long excludeId);

    @Insert("""
        INSERT INTO mv_enterprise (
          id, name, industry, scale_label, scale_value, contact_name, contact_phone, status, entry_date
        ) VALUES (
          #{id}, #{name}, #{industry}, #{scale}, #{scaleValue}, #{contact}, #{phone}, #{status}, #{entryDate}
        )
        """)
    int insertEnterprise(EnterpriseItem enterpriseItem);

    @Update("""
        UPDATE mv_enterprise
        SET name = #{name},
            industry = #{industry},
            scale_label = #{scale},
            scale_value = #{scaleValue},
            contact_name = #{contact},
            contact_phone = #{phone},
            status = #{status},
            entry_date = #{entryDate}
        WHERE id = #{id}
        """)
    int updateEnterprise(EnterpriseItem enterpriseItem);

    @Delete("DELETE FROM mv_enterprise WHERE id = #{id}")
    int deleteEnterprise(@Param("id") long id);

    @Select("""
        SELECT COUNT(*) FROM mv_space
        WHERE code = #{code}
          AND (#{excludeId} IS NULL OR id <> #{excludeId})
        """)
    int countSpaceByCode(@Param("code") String code, @Param("excludeId") Long excludeId);

    @Select("SELECT COUNT(*) FROM mv_contract WHERE enterprise_id = #{enterpriseId}")
    int countContractsByEnterpriseId(@Param("enterpriseId") long enterpriseId);

    @Select("SELECT COUNT(*) FROM mv_space WHERE enterprise_id = #{enterpriseId}")
    int countSpacesByEnterpriseId(@Param("enterpriseId") long enterpriseId);

    @Select("SELECT COUNT(*) FROM mv_parking_space WHERE enterprise_id = #{enterpriseId}")
    int countParkingByEnterpriseId(@Param("enterpriseId") long enterpriseId);

    @Select("SELECT COALESCE(MAX(id), 0) + 1 FROM mv_contract")
    long nextContractId();

    @Select("""
        SELECT COUNT(*) FROM mv_contract
        WHERE contract_no = #{contractNo}
          AND (#{excludeId} IS NULL OR id <> #{excludeId})
        """)
    int countContractByNo(@Param("contractNo") String contractNo, @Param("excludeId") Long excludeId);

    @Select("SELECT name FROM mv_enterprise WHERE id = #{id}")
    String findEnterpriseNameById(@Param("id") long id);

    @Insert("""
        INSERT INTO mv_contract (
          id, contract_no, enterprise_id, enterprise_name, contract_type, signing_date, expire_date, status, amount
        ) VALUES (
          #{id}, #{contractNo}, #{enterpriseId}, #{enterpriseName}, #{contractType}, #{signingDate}, #{expireDate}, #{status}, #{amount}
        )
        """)
    int insertContract(
        @Param("id") long id,
        @Param("contractNo") String contractNo,
        @Param("enterpriseId") long enterpriseId,
        @Param("enterpriseName") String enterpriseName,
        @Param("contractType") String contractType,
        @Param("signingDate") String signingDate,
        @Param("expireDate") String expireDate,
        @Param("status") String status,
        @Param("amount") int amount
    );

    @Update("""
        UPDATE mv_contract
        SET contract_no = #{contractNo},
            enterprise_id = #{enterpriseId},
            enterprise_name = #{enterpriseName},
            contract_type = #{contractType},
            signing_date = #{signingDate},
            expire_date = #{expireDate},
            status = #{status},
            amount = #{amount}
        WHERE id = #{id}
        """)
    int updateContract(
        @Param("id") long id,
        @Param("contractNo") String contractNo,
        @Param("enterpriseId") long enterpriseId,
        @Param("enterpriseName") String enterpriseName,
        @Param("contractType") String contractType,
        @Param("signingDate") String signingDate,
        @Param("expireDate") String expireDate,
        @Param("status") String status,
        @Param("amount") int amount
    );

    @Delete("DELETE FROM mv_contract WHERE id = #{id}")
    int deleteContract(@Param("id") long id);

    @Insert("""
        INSERT INTO mv_apply_record (
          id, apply_no, enterprise_name, contact_name, contact_phone, apply_date, status, reason
        ) VALUES (
          #{id}, #{applyNo}, #{name}, #{contact}, #{phone}, #{applyDate}, #{status}, #{reason}
        )
        """)
    int insertApply(
        @Param("id") long id,
        @Param("applyNo") String applyNo,
        @Param("name") String name,
        @Param("contact") String contact,
        @Param("phone") String phone,
        @Param("applyDate") String applyDate,
        @Param("status") String status,
        @Param("reason") String reason
    );

    @Update("""
        UPDATE mv_apply_record
        SET enterprise_name = #{name},
            contact_name = #{contact},
            contact_phone = #{phone},
            apply_date = #{applyDate},
            status = #{status},
            reason = #{reason}
        WHERE id = #{id}
        """)
    int updateApply(
        @Param("id") long id,
        @Param("name") String name,
        @Param("contact") String contact,
        @Param("phone") String phone,
        @Param("applyDate") String applyDate,
        @Param("status") String status,
        @Param("reason") String reason
    );

    @Delete("DELETE FROM mv_apply_record WHERE id = #{id}")
    int deleteApply(@Param("id") long id);

    @Select("SELECT COUNT(*) FROM mv_enterprise")
    int countEnterprises();

    @Select("SELECT COUNT(*) FROM mv_space WHERE status IN ('reserved', 'in-use')")
    int countUsedSpaces();

    @Select("SELECT COUNT(*) FROM mv_space")
    int countSpaces();

    @Select("SELECT COUNT(*) FROM mv_parking_space WHERE status = 'occupied'")
    int countOccupiedParking();

    @Select("SELECT COUNT(*) FROM mv_parking_space")
    int countParkingSpaces();

    @Select("SELECT COUNT(*) FROM mv_repair_order WHERE status IN ('pending', 'processing', 'timeout')")
    int countPendingRepairs();

    @Select("SELECT COUNT(*) FROM mv_repair_order WHERE repair_type = 'water'")
    int countRepairsByTypeWater();

    @Select("SELECT COUNT(*) FROM mv_repair_order WHERE repair_type = 'ac'")
    int countRepairsByTypeAc();

    @Select("SELECT COUNT(*) FROM mv_repair_order WHERE repair_type = 'fire'")
    int countRepairsByTypeFire();

    @Select("SELECT COUNT(*) FROM mv_repair_order WHERE repair_type = 'access'")
    int countRepairsByTypeAccess();

    @Select("SELECT COUNT(*) FROM mv_repair_order WHERE repair_type NOT IN ('water', 'ac', 'fire', 'access')")
    int countRepairsByTypeOther();

    @Select("SELECT COUNT(*) FROM mv_apply_record WHERE status IN ('pending', 'processing')")
    long countPendingApplies();

    @Select("SELECT COUNT(*) FROM mv_contract WHERE status = 'expiring'")
    long countExpiringContracts();

    @Select("SELECT COUNT(*) FROM mv_feedback WHERE status IN ('pending', 'processing')")
    long countUnreadFeedback();

    @Select({
        "<script>",
        "SELECT",
        "  id,",
        "  name,",
        "  industry,",
        "  scale_label AS scale,",
        "  scale_value AS scaleValue,",
        "  contact_name AS contact,",
        "  contact_phone AS phone,",
        "  status,",
        "  DATE_FORMAT(entry_date, '%Y-%m-%d') AS entryDate",
        "FROM mv_enterprise",
        "<where>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (name LIKE CONCAT('%', #{keyword}, '%')",
        "      OR contact_name LIKE CONCAT('%', #{keyword}, '%')",
        "      OR contact_phone LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "  <if test='status != null and status != \"\" and status != \"all\"'>",
        "    AND status = #{status}",
        "  </if>",
        "</where>",
        "ORDER BY id",
        "LIMIT #{offset}, #{pageSize}",
        "</script>"
    })
    List<EnterpriseItem> listEnterprises(@Param("keyword") String keyword, @Param("status") String status,
                                          @Param("offset") int offset, @Param("pageSize") int pageSize);

    @Select({
        "<script>",
        "SELECT COUNT(*) FROM mv_enterprise",
        "<where>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (name LIKE CONCAT('%', #{keyword}, '%')",
        "      OR contact_name LIKE CONCAT('%', #{keyword}, '%')",
        "      OR contact_phone LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "  <if test='status != null and status != \"\" and status != \"all\"'>",
        "    AND status = #{status}",
        "  </if>",
        "</where>",
        "</script>"
    })
    long countEnterprisesByFilter(@Param("keyword") String keyword, @Param("status") String status);

    @Select("""
        SELECT
          id,
          name,
          industry,
          scale_label AS scale,
          scale_value AS scaleValue,
          contact_name AS contact,
          contact_phone AS phone,
          status,
          DATE_FORMAT(entry_date, '%Y-%m-%d') AS entryDate
        FROM mv_enterprise
        WHERE id = #{id}
        """)
    EnterpriseItem getEnterprise(@Param("id") long id);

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
        "</script>"
    })
    List<SpaceItem> listSpaces(@Param("building") String building, @Param("keyword") String keyword);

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
          enterprise_name AS enterprise
        FROM mv_space
        WHERE id = #{id}
        """)
    SpaceItem getSpace(@Param("id") long id);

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

    @Select({
        "<script>",
        "SELECT",
        "  id,",
        "  apply_no AS applyNo,",
        "  enterprise_name AS name,",
        "  contact_name AS contact,",
        "  contact_phone AS phone,",
        "  DATE_FORMAT(apply_date, '%Y-%m-%d') AS applyDate,",
        "  status,",
        "  reason",
        "FROM mv_apply_record",
        "<where>",
        "  <if test='status != null and status != \"\" and status != \"all\"'>",
        "    AND status = #{status}",
        "  </if>",
        "</where>",
        "ORDER BY apply_date DESC, id DESC",
        "</script>"
    })
    List<ApplyItem> listApplies(@Param("status") String status);

    @Select("""
        SELECT
          id,
          apply_no AS applyNo,
          enterprise_name AS name,
          contact_name AS contact,
          contact_phone AS phone,
          DATE_FORMAT(apply_date, '%Y-%m-%d') AS applyDate,
          status,
          reason
        FROM mv_apply_record
        WHERE id = #{id}
        """)
    ApplyItem getApply(@Param("id") long id);

    @Select({
        "<script>",
        "SELECT",
        "  id,",
        "  contract_no AS contractNo,",
        "  enterprise_name AS enterpriseName,",
        "  contract_type AS contractType,",
        "  DATE_FORMAT(signing_date, '%Y-%m-%d') AS signingDate,",
        "  DATE_FORMAT(expire_date, '%Y-%m-%d') AS expireDate,",
        "  status,",
        "  amount",
        "FROM mv_contract",
        "<where>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (contract_no LIKE CONCAT('%', #{keyword}, '%')",
        "      OR enterprise_name LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "  <if test='status != null and status != \"\" and status != \"all\"'>",
        "    AND status = #{status}",
        "  </if>",
        "  <if test='type != null and type != \"\" and type != \"all\"'>",
        "    AND contract_type = #{type}",
        "  </if>",
        "</where>",
        "ORDER BY expire_date ASC, id DESC",
        "</script>"
    })
    List<ContractItem> listContracts(
        @Param("keyword") String keyword,
        @Param("status") String status,
        @Param("type") String type
    );

    @Select("""
        SELECT
          id,
          contract_no AS contractNo,
          enterprise_name AS enterpriseName,
          contract_type AS contractType,
          DATE_FORMAT(signing_date, '%Y-%m-%d') AS signingDate,
          DATE_FORMAT(expire_date, '%Y-%m-%d') AS expireDate,
          status,
          amount
        FROM mv_contract
        WHERE id = #{id}
        """)
    ContractItem getContract(@Param("id") long id);

    @Select({
        "<script>",
        "SELECT",
        "  id,",
        "  space_no AS spaceNo,",
        "  location,",
        "  IFNULL(plate_no, '-') AS plate,",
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
        "</script>"
    })
    List<ParkingSpaceItem> listParking(@Param("area") String area, @Param("keyword") String keyword);

    @Select("""
        SELECT
          id,
          space_no AS spaceNo,
          location,
          IFNULL(plate_no, '-') AS plate,
          IFNULL(enterprise_name, '-') AS enterprise,
          IFNULL(owner_name, '-') AS ownerName,
          status,
          IFNULL(DATE_FORMAT(entry_time, '%Y-%m-%d %H:%i:%s'), '-') AS entryTime
        FROM mv_parking_space
        WHERE id = #{id}
        """)
    ParkingSpaceItem getParking(@Param("id") long id);

    @Select("SELECT COALESCE(MAX(id), 0) + 1 FROM mv_parking_space")
    long nextParkingId();

    @Select("""
        SELECT COUNT(*) FROM mv_parking_space
        WHERE space_no = #{spaceNo}
          AND (#{excludeId} IS NULL OR id <> #{excludeId})
        """)
    int countParkingBySpaceNo(@Param("spaceNo") String spaceNo, @Param("excludeId") Long excludeId);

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

    @Delete("DELETE FROM mv_parking_space WHERE id = #{id}")
    int deleteParking(@Param("id") long id);

    @Select({
        "<script>",
        "SELECT",
        "  id,",
        "  repair_no AS repairNo,",
        "  repair_type AS type,",
        "  content,",
        "  reporter,",
        "  phone,",
        "  DATE_FORMAT(submit_time, '%Y-%m-%d %H:%i') AS submitTime,",
        "  status,",
        "  handler_name AS handler,",
        "  progress",
        "FROM mv_repair_order",
        "<where>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (repair_no LIKE CONCAT('%', #{keyword}, '%')",
        "      OR content LIKE CONCAT('%', #{keyword}, '%')",
        "      OR reporter LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "  <if test='status != null and status != \"\" and status != \"all\"'>",
        "    AND status = #{status}",
        "  </if>",
        "  <if test='type != null and type != \"\" and type != \"all\"'>",
        "    AND repair_type = #{type}",
        "  </if>",
        "</where>",
        "ORDER BY submit_time DESC, id DESC",
        "</script>"
    })
    List<RepairItem> listRepairs(
        @Param("keyword") String keyword,
        @Param("status") String status,
        @Param("type") String type
    );

    @Select("""
        SELECT
          id,
          repair_no AS repairNo,
          repair_type AS type,
          content,
          reporter,
          phone,
          DATE_FORMAT(submit_time, '%Y-%m-%d %H:%i') AS submitTime,
          status,
          handler_name AS handler,
          progress
        FROM mv_repair_order
        WHERE id = #{id}
        """)
    RepairItem getRepair(@Param("id") long id);

    @Insert("""
        INSERT INTO mv_repair_order (
          id, repair_no, repair_type, content, reporter, phone, submit_time, status, handler_name, progress
        ) VALUES (
          #{id}, #{repairNo}, #{type}, #{content}, #{reporter}, #{phone}, #{submitTime}, #{status}, #{handler}, #{progress}
        )
        """)
    int insertRepair(
        @Param("id") long id,
        @Param("repairNo") String repairNo,
        @Param("type") String type,
        @Param("content") String content,
        @Param("reporter") String reporter,
        @Param("phone") String phone,
        @Param("submitTime") String submitTime,
        @Param("status") String status,
        @Param("handler") String handler,
        @Param("progress") int progress
    );

    @Update("""
        UPDATE mv_repair_order
        SET repair_type = #{type},
            content = #{content},
            reporter = #{reporter},
            phone = #{phone},
            submit_time = #{submitTime},
            status = #{status},
            handler_name = #{handler},
            progress = #{progress}
        WHERE id = #{id}
        """)
    int updateRepair(
        @Param("id") long id,
        @Param("type") String type,
        @Param("content") String content,
        @Param("reporter") String reporter,
        @Param("phone") String phone,
        @Param("submitTime") String submitTime,
        @Param("status") String status,
        @Param("handler") String handler,
        @Param("progress") int progress
    );

    @Delete("DELETE FROM mv_repair_order WHERE id = #{id}")
    int deleteRepair(@Param("id") long id);

    @Insert("""
        INSERT INTO mv_notice (
          id, title, notice_type, content, status, publish_time, publish_date, publisher, views
        ) VALUES (
          #{id}, #{title}, #{type}, #{content}, #{status}, #{publishTime}, #{publishDate}, #{publisher}, #{views}
        )
        """)
    int insertNotice(
        @Param("id") long id,
        @Param("title") String title,
        @Param("type") String type,
        @Param("content") String content,
        @Param("status") String status,
        @Param("publishTime") String publishTime,
        @Param("publishDate") String publishDate,
        @Param("publisher") String publisher,
        @Param("views") int views
    );

    @Update("""
        UPDATE mv_notice
        SET title = #{title},
            notice_type = #{type},
            content = #{content},
            status = #{status},
            publish_time = #{publishTime},
            publish_date = #{publishDate},
            publisher = #{publisher},
            views = #{views}
        WHERE id = #{id}
        """)
    int updateNotice(
        @Param("id") long id,
        @Param("title") String title,
        @Param("type") String type,
        @Param("content") String content,
        @Param("status") String status,
        @Param("publishTime") String publishTime,
        @Param("publishDate") String publishDate,
        @Param("publisher") String publisher,
        @Param("views") int views
    );

    @Delete("DELETE FROM mv_notice WHERE id = #{id}")
    int deleteNotice(@Param("id") long id);

    @Select({
        "<script>",
        "SELECT",
        "  id,",
        "  title,",
        "  notice_type AS type,",
        "  content,",
        "  status,",
        "  DATE_FORMAT(publish_time, '%Y-%m-%d %H:%i') AS publishTime,",
        "  DATE_FORMAT(publish_date, '%Y-%m-%d') AS publishDate,",
        "  publisher,",
        "  views",
        "FROM mv_notice",
        "WHERE status = 'published'",
        "  <if test='range == \"week\"'>",
        "    AND publish_date &gt;= DATE_SUB(CURDATE(), INTERVAL 7 DAY)",
        "  </if>",
        "  <if test='range == \"month\"'>",
        "    AND publish_date &gt;= DATE_FORMAT(CURDATE(), '%Y-%m-01')",
        "  </if>",
        "  <if test='range == \"older\"'>",
        "    AND publish_date &lt; DATE_SUB(CURDATE(), INTERVAL 1 MONTH)",
        "  </if>",
        "ORDER BY publish_date DESC, id DESC",
        "</script>"
    })
    List<NoticeItem> listNotices(@Param("range") String range);

    @Select("""
        SELECT
          id,
          title,
          notice_type AS type,
          content,
          status,
          DATE_FORMAT(publish_time, '%Y-%m-%d %H:%i') AS publishTime,
          DATE_FORMAT(publish_date, '%Y-%m-%d') AS publishDate,
          publisher,
          views
        FROM mv_notice
        WHERE id = #{id}
        """)
    NoticeItem getNotice(@Param("id") long id);

    @Select({
        "<script>",
        "SELECT",
        "  id,",
        "  account,",
        "  name,",
        "  role_code AS role,",
        "  department,",
        "  phone,",
        "  DATE_FORMAT(last_login, '%Y-%m-%d %H:%i') AS lastLogin,",
        "  status",
        "FROM mv_admin_user",
        "<where>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (name LIKE CONCAT('%', #{keyword}, '%')",
        "      OR account LIKE CONCAT('%', #{keyword}, '%')",
        "      OR phone LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "  <if test='role != null and role != \"\" and role != \"all\"'>",
        "    AND role_code = #{role}",
        "  </if>",
        "  <if test='department != null and department != \"\" and department != \"all\"'>",
        "    AND department = #{department}",
        "  </if>",
        "</where>",
        "ORDER BY id",
        "</script>"
    })
    List<AdminItem> listAdmins(
        @Param("keyword") String keyword,
        @Param("role") String role,
        @Param("department") String department
    );

    @Select("""
        SELECT
          id,
          account,
          name,
          role_code AS role,
          department,
          phone,
          DATE_FORMAT(last_login, '%Y-%m-%d %H:%i') AS lastLogin,
          status
        FROM mv_admin_user
        WHERE id = #{id}
        """)
    AdminItem getAdmin(@Param("id") long id);

    @Insert("""
        INSERT INTO mv_admin_user (
          id, account, login_password, name, role_code, department, phone, last_login, status
        ) VALUES (
          #{id}, #{account}, #{password}, #{name}, #{role}, #{department}, #{phone}, NOW(), #{status}
        )
        """)
    int insertAdmin(
        @Param("id") long id,
        @Param("account") String account,
        @Param("password") String password,
        @Param("name") String name,
        @Param("role") String role,
        @Param("department") String department,
        @Param("phone") String phone,
        @Param("status") String status
    );

    @Update("""
        UPDATE mv_admin_user
        SET account = #{account},
            name = #{name},
            role_code = #{role},
            department = #{department},
            phone = #{phone},
            status = #{status}
        WHERE id = #{id}
        """)
    int updateAdmin(
        @Param("id") long id,
        @Param("account") String account,
        @Param("name") String name,
        @Param("role") String role,
        @Param("department") String department,
        @Param("phone") String phone,
        @Param("status") String status
    );

    @Update("UPDATE mv_admin_user SET login_password = #{password} WHERE id = #{id}")
    int updateAdminPassword(@Param("id") long id, @Param("password") String password);

    @Delete("DELETE FROM mv_admin_user WHERE id = #{id}")
    int deleteAdmin(@Param("id") long id);

    @Select({
        "<script>",
        "SELECT",
        "  id,",
        "  user_name AS userName,",
        "  feedback_type AS type,",
        "  content,",
        "  DATE_FORMAT(submit_time, '%Y-%m-%d %H:%i') AS submitTime,",
        "  status,",
        "  process_time AS processTime",
        "FROM mv_feedback",
        "<where>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (id LIKE CONCAT('%', #{keyword}, '%')",
        "      OR user_name LIKE CONCAT('%', #{keyword}, '%')",
        "      OR content LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "  <if test='status != null and status != \"\" and status != \"all\"'>",
        "    AND status = #{status}",
        "  </if>",
        "  <if test='type != null and type != \"\" and type != \"all\"'>",
        "    AND feedback_type = #{type}",
        "  </if>",
        "</where>",
        "ORDER BY submit_time DESC",
        "</script>"
    })
    List<FeedbackItem> listFeedbacks(
        @Param("keyword") String keyword,
        @Param("status") String status,
        @Param("type") String type
    );

    @Select("""
        SELECT
          id,
          user_name AS userName,
          feedback_type AS type,
          content,
          DATE_FORMAT(submit_time, '%Y-%m-%d %H:%i') AS submitTime,
          status,
          process_time AS processTime
        FROM mv_feedback
        WHERE id = #{id}
        """)
    FeedbackItem getFeedback(@Param("id") String id);

    @Insert("""
        INSERT INTO mv_feedback (
          id, user_name, feedback_type, content, submit_time, status, process_time
        ) VALUES (
          #{id}, #{userName}, #{type}, #{content}, #{submitTime}, #{status}, #{processTime}
        )
        """)
    int insertFeedback(
        @Param("id") String id,
        @Param("userName") String userName,
        @Param("type") String type,
        @Param("content") String content,
        @Param("submitTime") String submitTime,
        @Param("status") String status,
        @Param("processTime") Integer processTime
    );

    @Update("""
        UPDATE mv_feedback
        SET user_name = #{userName},
            feedback_type = #{type},
            content = #{content},
            submit_time = #{submitTime},
            status = #{status},
            process_time = #{processTime}
        WHERE id = #{id}
        """)
    int updateFeedback(
        @Param("id") String id,
        @Param("userName") String userName,
        @Param("type") String type,
        @Param("content") String content,
        @Param("submitTime") String submitTime,
        @Param("status") String status,
        @Param("processTime") Integer processTime
    );

    @Delete("DELETE FROM mv_feedback WHERE id = #{id}")
    int deleteFeedback(@Param("id") String id);

    // ==================== 企业入驻用户相关 ====================

    @Select("SELECT COALESCE(MAX(id), 0) + 1 FROM mv_enterprise_user")
    long nextEnterpriseUserId();

    @Select("SELECT COUNT(*) FROM mv_enterprise_user WHERE account = #{account}")
    int countEnterpriseUserByAccount(@Param("account") String account);

    @Select("""
        SELECT
          id,
          account,
          login_password AS passwordHash,
          enterprise_name AS enterpriseName,
          contact_name AS contactName,
          phone,
          status,
          apply_id AS applyId,
          DATE_FORMAT(last_login, '%Y-%m-%d %H:%i') AS lastLogin
        FROM mv_enterprise_user
        WHERE account = #{account}
        LIMIT 1
        """)
    EnterpriseUserItem findEnterpriseUserByAccount(@Param("account") String account);

    @Select("""
        SELECT
          id,
          account,
          login_password AS passwordHash,
          enterprise_name AS enterpriseName,
          contact_name AS contactName,
          phone,
          status,
          apply_id AS applyId,
          DATE_FORMAT(last_login, '%Y-%m-%d %H:%i') AS lastLogin
        FROM mv_enterprise_user
        WHERE id = #{id}
        """)
    EnterpriseUserItem getEnterpriseUserById(@Param("id") long id);

    @Insert("""
        INSERT INTO mv_enterprise_user (
          id, account, login_password, enterprise_name, contact_name, phone, status, apply_id
        ) VALUES (
          #{id}, #{account}, #{password}, #{enterpriseName}, #{contactName}, #{phone}, #{status}, #{applyId}
        )
        """)
    int insertEnterpriseUser(
        @Param("id") long id,
        @Param("account") String account,
        @Param("password") String password,
        @Param("enterpriseName") String enterpriseName,
        @Param("contactName") String contactName,
        @Param("phone") String phone,
        @Param("status") String status,
        @Param("applyId") Long applyId
    );

    @Update("UPDATE mv_enterprise_user SET last_login = NOW() WHERE id = #{id}")
    int updateEnterpriseUserLastLogin(@Param("id") long id);

    @Update("UPDATE mv_enterprise_user SET status = #{status}, apply_id = #{applyId} WHERE id = #{id}")
    int updateEnterpriseUserApply(@Param("id") long id, @Param("status") String status, @Param("applyId") Long applyId);

    @Select("""
        SELECT
          a.id,
          a.apply_no AS applyNo,
          a.enterprise_name AS enterpriseName,
          a.contact_name AS contactName,
          a.contact_phone AS contactPhone,
          a.industry,
          a.scale,
          a.address,
          a.description,
          a.status,
          DATE_FORMAT(a.submit_time, '%Y-%m-%d %H:%i') AS submitTime
        FROM mv_apply_record a
        INNER JOIN mv_enterprise_user u ON u.enterprise_name = a.enterprise_name
        WHERE u.id = #{userId}
        ORDER BY a.submit_time DESC
        """)
    List<com.medicalvalley.server.modules.settlement.SettlementApplyItem> listSettlementApplies(@Param("userId") long userId);

    @Select("SELECT type, code, label, sort_order FROM mv_dict ORDER BY type, sort_order")
    List<com.medicalvalley.server.modules.dict.DictItem> listAllDicts();

    @Select("SELECT type, code, label, sort_order FROM mv_dict WHERE type = #{type} ORDER BY sort_order")
    List<com.medicalvalley.server.modules.dict.DictItem> listDictsByType(@Param("type") String type);

    // ==================== 企业入驻平台专用查询 ====================

    @Select("""
        SELECT
          id,
          contract_no AS contractNo,
          enterprise_name AS enterpriseName,
          contract_type AS contractType,
          DATE_FORMAT(signing_date, '%Y-%m-%d') AS signingDate,
          DATE_FORMAT(expire_date, '%Y-%m-%d') AS expireDate,
          status,
          amount
        FROM mv_contract
        WHERE enterprise_name = #{enterpriseName}
        ORDER BY expire_date ASC, id DESC
        """)
    List<com.medicalvalley.server.modules.settlement.SettlementContractItem> listSettlementContracts(@Param("enterpriseName") String enterpriseName);

    @Select("""
        SELECT
          id,
          repair_no AS repairNo,
          repair_type AS type,
          content,
          reporter,
          phone,
          DATE_FORMAT(submit_time, '%Y-%m-%d %H:%i') AS submitTime,
          status,
          IFNULL(handler_name, '-') AS handler,
          progress
        FROM mv_repair_order
        WHERE enterprise_name = #{enterpriseName}
        ORDER BY submit_time DESC, id DESC
        """)
    List<com.medicalvalley.server.modules.settlement.SettlementRepairItem> listSettlementRepairs(@Param("enterpriseName") String enterpriseName);

    @Select("""
        SELECT
          id,
          title,
          notice_type AS type,
          content,
          status,
          DATE_FORMAT(publish_time, '%Y-%m-%d %H:%i') AS publishTime,
          DATE_FORMAT(publish_date, '%Y-%m-%d') AS publishDate,
          publisher,
          views
        FROM mv_notice
        WHERE status = 'published'
        ORDER BY publish_date DESC, id DESC
        """)
    List<com.medicalvalley.server.modules.settlement.SettlementNoticeItem> listSettlementNotices();

    // ==================== Dashboard 统计查询 ====================

    @Select("""
        SELECT COUNT(*) FROM mv_enterprise
        WHERE entry_date >= DATE_SUB(CURDATE(), INTERVAL 6 MONTH)
        GROUP BY DATE_FORMAT(entry_date, '%Y-%m')
        ORDER BY DATE_FORMAT(entry_date, '%Y-%m')
        """)
    List<Integer> listEnterpriseGrowthByMonth();

    @Select("""
        SELECT COUNT(*) FROM mv_contract
        WHERE signing_date >= DATE_SUB(CURDATE(), INTERVAL 6 MONTH)
        GROUP BY DATE_FORMAT(signing_date, '%Y-%m')
        ORDER BY DATE_FORMAT(signing_date, '%Y-%m')
        """)
    List<Integer> listContractTrendByMonth();
}
