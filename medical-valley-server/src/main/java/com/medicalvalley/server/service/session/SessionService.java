package com.medicalvalley.server.service.session;

import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.modules.settlement.SettlementAuthUser;

public interface SessionService {

    void saveAdminSession(String token, AuthUser user);

    AuthUser getAdminUser(String token);

    void removeAdminSession(String token);

    void saveSettlementSession(String token, SettlementAuthUser user);

    SettlementAuthUser getSettlementUser(String token);

    void removeSettlementSession(String token);
}
