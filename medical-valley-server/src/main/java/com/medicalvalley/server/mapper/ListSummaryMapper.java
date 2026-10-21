package com.medicalvalley.server.mapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.*;

/** SQL 标识符仅从静态白名单取得；聚合不受列表分页影响。 */
@Mapper
public interface ListSummaryMapper {
    /** 各资源的总量及适用的扩展指标。 */
    record Totals(long total, BigDecimal amount, long nearExpiryCount, long todayLoginCount) {}
    /** 某一状态或类别的记录数量。 */
    record Bucket(String name, long count) {}
    /**
     * 查询资源总量及其扩展指标。
     * @param resource 静态白名单中的资源代码
     * @return 总量、金额和适用的提醒指标
     */
    @SelectProvider(type = Sql.class, method = "totals")
    @Options(useCache = false, flushCache = Options.FlushCachePolicy.TRUE)
    Totals totals(@Param("resource") String resource);
    /**
     * 按状态或类型统计资源数量。
     * @param resource 静态白名单中的资源代码
     * @param dimension 统计维度，支持 {@code status} 或 {@code type}
     * @return 各分类及其数量
     */
    @SelectProvider(type = Sql.class, method = "buckets")
    @Options(useCache = false, flushCache = Options.FlushCachePolicy.TRUE)
    List<Bucket> buckets(@Param("resource") String resource, @Param("dimension") String dimension);

    class Sql {
        /** 将资源代码映射到固定表名，禁止直接拼入调用方输入。 */
        public static String table(String resource) {
            return switch (resource) {
                case "contract" -> "mv_contract";
                case "repair" -> "mv_repair_order";
                case "feedback" -> "mv_feedback";
                case "admin" -> "mv_admin_user";
                case "apply" -> "mv_apply_record";
                case "notice" -> "mv_notice";
                case "space" -> "mv_space";
                case "parking" -> "mv_parking_space";
                default -> throw new IllegalArgumentException("不支持的统计资源");
            };
        }
        private static String where(String resource) { return ""; }
        /**
         * 构造企业端状态统计条件，限定到认证用户可见的数据。
         * @param args Mapper 参数及已认证的企业和用户 ID
         * @return MyBatis SQL 模板
         */
        public static String settlementBuckets(Map<String, Object> args) {
            String resource = (String) args.get("resource");
            String condition = switch (resource) {
                case "apply" -> "((#{enterpriseId} IS NOT NULL AND enterprise_id=#{enterpriseId}) OR owner_user_id=#{userId})";
                case "contract" -> "(#{enterpriseId} IS NOT NULL AND enterprise_id=#{enterpriseId})";
                case "repair", "feedback" -> "((#{enterpriseId} IS NOT NULL AND enterprise_id=#{enterpriseId}) OR (enterprise_id IS NULL AND owner_user_id=#{userId}))";
                default -> throw new IllegalArgumentException("不支持的企业统计资源");
            };
            return "SELECT status AS name,COUNT(*) AS count FROM " + table(resource) + " WHERE " + condition + " GROUP BY status";
        }
        /**
         * 构造指定资源的全量指标查询。
         * @param args Mapper 参数
         * @return MyBatis SQL 模板
         */
        public static String totals(Map<String, Object> args) {
            String resource = (String) args.get("resource");
            String amount = "contract".equals(resource) ? "COALESCE(SUM(amount),0)" : "0";
            String near = "contract".equals(resource)
                ? "COALESCE(SUM(status IN ('active','expiring') AND expire_date BETWEEN CURRENT_DATE AND DATE_ADD(CURRENT_DATE, INTERVAL 3 DAY)),0)" : "0";
            String login = "admin".equals(resource) ? "COALESCE(SUM(DATE(last_login)=CURRENT_DATE),0)" : "0";
            return "SELECT COUNT(*) AS total," + amount + " AS amount," + near + " AS nearExpiryCount," + login + " AS todayLoginCount FROM " + table(resource) + where(resource);
        }
        /**
         * 按白名单字段构造分类数量查询。
         * @param args Mapper 参数中的资源代码和统计维度
         * @return MyBatis SQL 模板
         */
        public static String buckets(Map<String, Object> args) {
            String resource = (String) args.get("resource");
            String dimension = (String) args.get("dimension");
            String column;
            if ("status".equals(dimension)) column = "status";
            else if ("type".equals(dimension)) column = switch (resource) {
                case "contract" -> "contract_type";
                case "repair" -> "repair_type";
                case "feedback" -> "feedback_type";
                case "notice" -> "notice_type";
                case "admin" -> "role_code";
                default -> "status";
            };
            else throw new IllegalArgumentException("不支持的统计维度");
            return "SELECT " + column + " AS name,COUNT(*) AS count FROM " + table(resource) + where(resource) + " GROUP BY " + column;
        }
    }
}
