package com.medicalvalley.server.service.session;

import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.modules.settlement.SettlementAuthUser;

/**
 * 管理园区管理员与企业用户的持久化登录会话。
 * 两类会话分别存取和撤销，密码或账号状态变更时可按用户撤销其他会话。
 *
 * @author Medical Valley
 * @date 2026/10/16
 */
public interface SessionService {
    /** 必须在账号行锁后调用，不做过期范围清理、不刷新TTL。 */
    boolean lockValidSession(String token, String domain, long userId);


    /** 保存管理员会话。
     * @param token 会话令牌
     * @param user 已认证的管理员信息
     */
    void saveAdminSession(String token, AuthUser user);

    /** 根据令牌读取管理员会话；会话失效时返回 {@code null}。
     * @param token 会话令牌
     * @return 管理员信息；会话失效时返回 {@code null}
     */
    AuthUser getAdminUser(String token);

    /** 撤销指定管理员会话。
     * @param token 会话令牌
     */
    void removeAdminSession(String token);

    /** 删除该管理员除保留令牌外的全部会话；保留令牌为 {@code null} 时全部删除。
     * @param userId 管理员用户 ID
     * @param keepToken 要保留的会话令牌
     */
    void removeOtherAdminSessions(long userId, String keepToken);

    /** 保存企业用户会话。
     * @param token 会话令牌
     * @param user 已认证的企业用户信息
     */
    void saveSettlementSession(String token, SettlementAuthUser user);

    /** 根据令牌读取企业用户会话；会话失效时返回 {@code null}。
     * @param token 会话令牌
     * @return 企业用户信息；会话失效时返回 {@code null}
     */
    SettlementAuthUser getSettlementUser(String token);

    /** 撤销指定企业用户会话。
     * @param token 会话令牌
     */
    void removeSettlementSession(String token);

    /** 删除该企业用户除保留令牌外的全部会话；保留令牌为 {@code null} 时全部删除。
     * @param userId 企业用户 ID
     * @param keepToken 要保留的会话令牌
     */
    void removeOtherSettlementSessions(long userId, String keepToken);
}
