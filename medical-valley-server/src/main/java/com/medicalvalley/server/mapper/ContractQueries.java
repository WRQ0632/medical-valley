package com.medicalvalley.server.mapper;

import com.medicalvalley.server.modules.contract.ContractItem;
import com.medicalvalley.server.modules.contract.ContractMonthlyAmount;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 合同管理与目录查询。
 */
public interface ContractQueries {

    /**
     * 插入合同记录。
     * @return 插入行数
     */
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

    /**
     * 更新合同信息。
     * @return 更新行数
     */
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

    /**
     * 删除合同记录。
     * @param id 合同ID
     * @return 删除行数
     */
    @Delete("DELETE FROM mv_contract WHERE id = #{id}")
    int deleteContract(@Param("id") long id);

    /**
     * 查询自当前月起向前 monthsBack 个月以来的合同金额月度汇总。
     * 仅返回有合同签订的月份，无数据月份由服务层补零。
     * @param monthsBack 向前回溯的月数（0 表示仅当月）
     * @return 每月合同金额合计列表（按月份升序）
     */
    @Select("""
        SELECT
          DATE_FORMAT(signing_date, '%Y-%m') AS month,
          SUM(amount) AS amount
        FROM mv_contract
        WHERE signing_date >= DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL #{monthsBack} MONTH), '%Y-%m-01')
        GROUP BY DATE_FORMAT(signing_date, '%Y-%m')
        ORDER BY month
        """)
    List<ContractMonthlyAmount> listContractAmountSinceMonths(@Param("monthsBack") int monthsBack);

    /**
     * 查询未来指定天数内即将到期的合同（未过期且到期日落在范围内）。
     * @param days 未来天数
     * @param limit 最大返回条数
     * @return 即将到期合同列表（按到期日期升序）
     */
    @Select("""
        SELECT
          id,
          contract_no AS contractNo,
          enterprise_id AS enterpriseId,
          enterprise_name AS enterpriseName,
          contract_type AS contractType,
          DATE_FORMAT(signing_date, '%Y-%m-%d') AS signingDate,
          DATE_FORMAT(expire_date, '%Y-%m-%d') AS expireDate,
          status,
          amount
        FROM mv_contract
        WHERE status <> 'expired'
          AND expire_date >= CURDATE()
          AND expire_date <= DATE_ADD(CURDATE(), INTERVAL #{days} DAY)
        ORDER BY expire_date ASC, id DESC
        LIMIT #{limit}
        """)
    List<ContractItem> listExpiringContracts(@Param("days") int days, @Param("limit") int limit);

    /**
     * 统计未来指定天数内即将到期的合同数量。
     * @param days 未来天数
     * @return 即将到期合同数量
     */
    @Select("""
        SELECT COUNT(*) FROM mv_contract
        WHERE status <> 'expired'
          AND expire_date >= CURDATE()
          AND expire_date <= DATE_ADD(CURDATE(), INTERVAL #{days} DAY)
        """)
    long countExpiringContractsWithin(@Param("days") int days);

    /**
     * 分页查询合同列表。
     * @param keyword 关键词（合同编号、企业名称）
     * @param status 合同状态
     * @param type 合同类型
     * @param offset 偏移量
     * @param pageSize 每页大小
     * @return 合同列表
     */
    @Select({
        "<script>",
        "SELECT",
        "  id,",
        "  contract_no AS contractNo,",
        "  enterprise_id AS enterpriseId,",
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
        "LIMIT #{offset}, #{pageSize}",
        "</script>"
    })
    List<ContractItem> listContracts(
        @Param("keyword") String keyword,
        @Param("status") String status,
        @Param("type") String type,
        @Param("offset") int offset,
        @Param("pageSize") int pageSize
    );

    /**
     * 根据筛选条件统计合同数量。
     * @param keyword 关键词（合同编号、企业名称）
     * @param status 合同状态
     * @param type 合同类型
     * @return 符合条件的合同数量
     */
    @Select({
        "<script>",
        "SELECT COUNT(*) FROM mv_contract",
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
        "</script>"
    })
    long countContractsByFilter(
        @Param("keyword") String keyword,
        @Param("status") String status,
        @Param("type") String type
    );

    /**
     * 根据ID获取合同详情。
     * @param id 合同ID
     * @return 合同信息
     */
    @Select("""
        SELECT
          id,
          contract_no AS contractNo,
          enterprise_id AS enterpriseId,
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
}
