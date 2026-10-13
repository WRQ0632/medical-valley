package com.medicalvalley.server.service.session;

import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.modules.settlement.SettlementAuthUser;

public interface SessionService {

    void saveAdminSession(String token, AuthUser user);

    AuthUser getAdminUser(String token);

    void removeAdminSession(String token);

    /** 删除该管理员除 keepToken 外的全部会话（keepToken 为 null 时全部删除）。 */
    void removeOtherAdminSessions(long userId, String keepToken);

    void saveSettlementSession(String token, SettlementAuthUser user);

    SettlementAuthUser getSettlementUser(String token);

    void removeSettlementSession(String token);

    /** 删除该企业用户除 keepToken 外的全部会话（keepToken 为 null 时全部删除）。 */
    void removeOtherSettlementSessions(long userId, String keepToken);
}
