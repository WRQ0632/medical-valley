package com.medicalvalley.server.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 业务编号发号器查询及默认序列方法。
 */
public interface IdSequenceQueries {

    /**
     * 递增指定名称的ID序列。
     * 通过行锁 + LAST_INSERT_ID 保证并发安全（需在事务内与 currentIdSequence 配合调用）。
     * @param name 序列名称
     * @return 影响行数
     */
    @Insert("""
        INSERT INTO mv_id_generator (name, value)
        VALUES (#{name}, LAST_INSERT_ID(1))
        ON DUPLICATE KEY UPDATE value = LAST_INSERT_ID(value + 1)
        """)
    int bumpIdSequence(@Param("name") String name);

    /**
     * 读取当前连接最近一次生成的序列值。
     * @return 当前序列值
     */
    @Select("SELECT LAST_INSERT_ID()")
    long currentIdSequence();

    /**
     * 获取指定名称的下一个序列值。
     * @param name 序列名称
     * @return 下一个序列值
     */
    private long nextSequence(String name) {
        bumpIdSequence(name);
        return currentIdSequence();
    }

    /**
     * 获取下一个公告ID。
     * @return 下一个可用的公告ID
     */
    default long nextNoticeId() {
        return nextSequence("notice");
    }

    /**
     * 获取下一个管理员用户ID。
     * @return 下一个可用的管理员ID
     */
    default long nextAdminId() {
        return nextSequence("admin");
    }

    /**
     * 获取下一个反馈序列号。
     * @return 下一个可用的反馈序列号
     */
    default long nextFeedbackSequence() {
        return nextSequence("feedback");
    }

    /**
     * 获取下一个申请记录ID。
     * @return 下一个可用的申请ID
     */
    default long nextApplyId() {
        return nextSequence("apply");
    }

    /**
     * 获取下一个维修工单ID。
     * @return 下一个可用的维修工单ID
     */
    default long nextRepairId() {
        return nextSequence("repair");
    }

    /**
     * 获取下一个场地ID。
     * @return 下一个可用的场地ID
     */
    default long nextSpaceId() {
        return nextSequence("space");
    }

    /**
     * 获取下一个企业ID。
     * @return 下一个可用的企业ID
     */
    default long nextEnterpriseId() {
        return nextSequence("enterprise");
    }

    /**
     * 获取下一个合同ID。
     * @return 下一个可用的合同ID
     */
    default long nextContractId() {
        return nextSequence("contract");
    }

    /**
     * 获取下一个车位ID。
     * @return 下一个可用的车位ID
     */
    default long nextParkingId() {
        return nextSequence("parking");
    }

    /**
     * 获取下一个企业用户ID。
     * @return 下一个可用的企业用户ID
     */
    default long nextEnterpriseUserId() {
        return nextSequence("enterprise_user");
    }
}
