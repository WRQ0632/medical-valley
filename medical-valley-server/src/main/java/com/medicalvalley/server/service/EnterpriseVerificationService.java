package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.EnterpriseVerificationMapper;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.security.UserContext;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 所有核验授权和撤销统一在事务中写入账号状态与审计。 */
@Service
public class EnterpriseVerificationService {
    private final EnterpriseVerificationMapper mapper;
    private final ParkQueryMapper park;
    public EnterpriseVerificationService(EnterpriseVerificationMapper mapper, ParkQueryMapper park) { this.mapper=mapper; this.park=park; }
    /** 分页查询企业账号核验状态；执行前校验管理员查看权限。
     * @param keyword 账号或企业名称关键词
     * @param verified 核验状态筛选；{@code null} 表示不过滤
     * @param page 页码
     * @param size 每页条数
     * @return 企业账号分页结果
     */
    public PageResponse<EnterpriseVerificationMapper.Account> list(String keyword, Boolean verified, int page, int size) {
        actor("apply:view"); bounds(page,size); keyword=keyword(keyword);
        return PageResponse.of(mapper.list(keyword,verified,(page-1)*size,size),mapper.count(keyword,verified),page,size);
    }
    /** 搜索可绑定的有效企业；执行前校验管理员更新权限。
     * @param keyword 企业名称关键词或企业 ID
     * @return 可绑定企业列表
     */
    public java.util.List<EnterpriseVerificationMapper.Target> targets(String keyword) { actor("apply:update"); return mapper.targets(keyword(keyword)); }
    /** 分页查询账号核验审计记录；执行前校验管理员查看权限。
     * @param id 企业用户 ID
     * @param page 页码
     * @param size 每页条数
     * @return 核验审计分页结果
     */
    public PageResponse<EnterpriseVerificationMapper.Audit> audits(long id,int page,int size) {
        actor("apply:view"); bounds(page,size);
        return PageResponse.of(mapper.audits(id,(page-1)*size,size),mapper.auditCount(id),page,size);
    }
    /** 按预期版本手动核验账号归属，并在同一事务内记录审计。
     * @param id 企业用户 ID
     * @param targetId 目标企业 ID
     * @param revision 页面读取的核验版本
     * @param evidence 核验依据
     */
    @Transactional
    public void verify(long id,long targetId,long revision,String evidence) {
        var operator=actor("apply:update"); var before=require(id); checkRevision(before,revision);
        if (before.applyId()!=null && Objects.equals(park.getApplyOwner(before.applyId()),id)) {
            var application=park.lockApply(before.applyId());
            if (application!=null && java.util.List.of("pending","processing").contains(application.status()))
                throw new IllegalArgumentException("账号有待审核申请，请通过申请审批完成核验");
        }
        grant(before,targetId,evidence,operator,"manual",null);
    }
    /** 按预期版本撤销账号归属核验，并在同一事务内记录审计。
     * @param id 企业用户 ID
     * @param revision 页面读取的核验版本
     * @param evidence 撤销依据
     */
    @Transactional
    public void revoke(long id,long revision,String evidence) {
        var operator=actor("apply:update"); var before=require(id); checkRevision(before,revision);
        if (!before.enterpriseVerified()) throw new IllegalArgumentException("账号当前未核验，请刷新列表");
        revoke(before,evidence,operator,"manual",null);
    }
    /** 审批企业入驻申请时完成归属核验；无企业用户所有者的历史申请不授权。
     * @param applyId 入驻申请 ID
     * @param targetId 目标企业 ID
     * @param evidence 审批核验依据
     */
    @Transactional
    public void approve(long applyId,long targetId,String evidence) {
        var operator=actor("apply:update"); Long owner=park.getApplyOwner(applyId);
        if (owner==null) return; // 管理端创建及未确认提交者的历史申请不能给账号授权。
        var before=require(owner);
        if (!Objects.equals(before.applyId(),applyId)) throw new IllegalArgumentException("该申请已不是账号当前申请，请审核最新申请");
        grant(before,targetId,evidence,operator,"approval",applyId);
    }
    /** 撤回已关联账号的申请核验，并记录撤销依据。
     * @param applyId 入驻申请 ID
     * @param evidence 撤销依据
     */
    @Transactional
    public void withdraw(long applyId,String evidence) {
        var operator=actor("apply:update"); Long owner=park.getApplyOwner(applyId);
        if (owner==null) return;
        var before=require(owner);
        if (Objects.equals(before.applyId(),applyId) && before.enterpriseVerified())
            revoke(before,evidence,operator,"approval",applyId);
    }
    /** 企业删除或停用时批量撤销其全部已核验账号（同事务、逐条写审计，审计快照保留企业 ID）。 */
    @Transactional
    public int revokeAllForEnterprise(long enterpriseId,String evidence) {
        var operator=actor("enterprise:update");
        var accounts=mapper.lockVerifiedByEnterprise(enterpriseId);
        for (var before : accounts) revoke(before,evidence,operator,"enterprise",null);
        return accounts.size();
    }
    private void grant(EnterpriseVerificationMapper.State before,long targetId,String evidence,AuthUser operator,String source,Long applyId) {
        if (!java.util.List.of("active","pending").contains(before.status())) throw new IllegalArgumentException("账号已被禁用，不能核验授权");
        if (before.enterpriseVerified()) {
            if (!Objects.equals(before.enterpriseId(),targetId)) throw new IllegalArgumentException("账号已核验其他企业，请先撤销原核验");
            if ("approval".equals(source)) return; // 普通重复保存不产生新的授权。
            throw new IllegalArgumentException("账号已核验该企业，请刷新列表");
        }
        evidence=evidence(evidence);
        var target=mapper.lockTarget(targetId);
        if (target==null || !"active".equals(target.status())) throw new IllegalArgumentException("请选择存在且启用的目标企业");
        mapper.grant(before.id(),targetId,target.name());
        append(before,targetId,true,evidence,operator,source,applyId,"verify");
    }
    private void revoke(EnterpriseVerificationMapper.State before,String evidence,AuthUser operator,String source,Long applyId) {
        evidence=evidence(evidence); mapper.revoke(before.id());
        append(before,before.enterpriseId(),false,evidence,operator,source,applyId,"revoke");
    }
    private void append(EnterpriseVerificationMapper.State before,Long target,boolean verified,String evidence,AuthUser operator,String source,Long applyId,String action) {
        mapper.audit(new EnterpriseVerificationMapper.Audit(0,before.id(),before.account(),operator.userId(),operator.name(),source,applyId,action,
            before.enterpriseId(),target,before.enterpriseVerified(),verified,evidence,""));
    }
    private EnterpriseVerificationMapper.State require(long id) { var state=mapper.lock(id); if(state==null)throw new IllegalArgumentException("账号不存在"); return state; }
    private void checkRevision(EnterpriseVerificationMapper.State before,long revision) { if(before.revision()!=revision)throw new IllegalArgumentException("账号核验状态已变化，请刷新后重试"); }
    private AuthUser actor(String permission) {
        Object value=UserContext.getCurrentUser();
        if (!(value instanceof AuthUser user) || user.userId()==null || !user.permissions().contains(permission)) throw new SecurityException("没有企业核验操作权限");
        return user;
    }
    private String evidence(String value) { if(value==null || value.isBlank() || value.trim().length()>1000)throw new IllegalArgumentException("请填写不超过 1000 字的核验依据或撤销原因"); return value.trim(); }
    private String keyword(String value) { if(value==null)return ""; if(value.length()>100)throw new IllegalArgumentException("搜索关键词过长"); return value.trim(); }
    private void bounds(int page,int size) { com.medicalvalley.server.common.PageBounds.check(page,size); }
}
