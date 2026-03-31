package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.admin.AdminItem;
import com.medicalvalley.server.modules.admin.AdminUpsertRequest;
import com.medicalvalley.server.security.PasswordHasher;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminService {

    private final ParkQueryMapper parkQueryMapper;
    private final PasswordHasher passwordHasher;

    public AdminService(ParkQueryMapper parkQueryMapper, PasswordHasher passwordHasher) {
        this.parkQueryMapper = parkQueryMapper;
        this.passwordHasher = passwordHasher;
    }

    public PageResponse<AdminItem> listAdmins(String keyword, String role, String department) {
        return PageResponse.of(parkQueryMapper.listAdmins(keyword, role, department));
    }

    public AdminItem getAdmin(long id) {
        return parkQueryMapper.getAdmin(id);
    }

    @Transactional
    public AdminItem createAdmin(AdminUpsertRequest request) {
        validateAdminAccount(request.account(), null);
        String password = normalizePassword(request.password(), true);
        long id = parkQueryMapper.nextAdminId();
        parkQueryMapper.insertAdmin(
            id, request.account().trim(), passwordHasher.hash(password),
            request.name().trim(), request.role().trim(), request.department().trim(),
            request.phone().trim(), request.status().trim()
        );
        return parkQueryMapper.getAdmin(id);
    }

    @Transactional
    public AdminItem updateAdmin(long id, AdminUpsertRequest request) {
        AdminItem current = parkQueryMapper.getAdmin(id);
        if (current == null) {
            throw new IllegalArgumentException("管理员不存在");
        }
        validateAdminAccount(request.account(), id);
        parkQueryMapper.updateAdmin(
            id, request.account().trim(), request.name().trim(),
            request.role().trim(), request.department().trim(), request.phone().trim(), request.status().trim()
        );
        if (request.password() != null && !request.password().isBlank()) {
            parkQueryMapper.updateAdminPassword(id, passwordHasher.hash(normalizePassword(request.password(), false)));
        }
        return parkQueryMapper.getAdmin(id);
    }

    @Transactional
    public void deleteAdmin(long id) {
        AdminItem current = parkQueryMapper.getAdmin(id);
        if (current == null) {
            throw new IllegalArgumentException("管理员不存在");
        }
        parkQueryMapper.deleteAdmin(id);
    }

    private void validateAdminAccount(String account, Long excludeId) {
        if (parkQueryMapper.countAdminByAccount(account.trim(), excludeId) > 0) {
            throw new IllegalArgumentException("管理员账号已存在");
        }
    }

    private String normalizePassword(String password, boolean required) {
        if (password == null || password.isBlank()) {
            if (required) {
                throw new IllegalArgumentException("密码不能为空");
            }
            return null;
        }
        return password.trim();
    }
}
