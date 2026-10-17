package com.medicalvalley.server.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medicalvalley.server.mapper.ApplyTaskMapper;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.settlement.*;
import java.io.IOException;
import java.util.HashMap;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * 管理企业端入驻办理草稿和暂存材料，并在提交时创建正式申请。
 * 写入操作先锁定企业账号，再锁定任务和相关记录，并通过版本号拒绝过期修改。
 *
 * @author Medical Valley
 * @date 2026/10/16
 */
@Service
public class ApplyTaskService {
    private final SettlementService settlement;
    private final ParkQueryMapper users;
    private final ApplyTaskMapper mapper;
    private final ObjectMapper json;
    private final ApplyMaterialRecognition recognition;
    public ApplyTaskService(SettlementService settlement, ParkQueryMapper users, ApplyTaskMapper mapper,
            ObjectMapper json, ApplyMaterialRecognition recognition) {
        this.settlement=settlement; this.users=users; this.mapper=mapper; this.json=json; this.recognition=recognition;
    }
    private long owner(String token) {
        var user=settlement.getCurrentUser(token);
        if(user==null) throw new IllegalArgumentException("请先登录");
        return user.enterpriseUserId();
    }
    // 与正式提交相同的锁序：账号 -> 任务 -> 正式申请，避免上传/保存/提交互相越过状态门禁。
    private long lockOwner(String token) {
        long id=owner(token);
        var user=users.lockEnterpriseUser(id);
        if(user==null || !Set.of("active","pending").contains(user.status()))
            throw new IllegalArgumentException("账号不存在或已被禁用，请重新登录");
        return id;
    }
    /** 查询当前企业用户最近的办理任务。
     * @param token 当前企业用户会话令牌
     * @return 最近任务；没有任务时返回 {@code null}
     */
    public ApplyTaskItem latest(String token) {
        var row=mapper.latest(owner(token));
        return row==null ? null : item(row);
    }
    /** 按办理任务 ID 读取本人任务，供已保存对话中的入驻卡片恢复。
     * @param token 当前企业用户会话令牌
     * @param id 办理任务 ID
     * @return 本人任务
     */
    public ApplyTaskItem get(String token,String id) {
        var row=mapper.find(id,owner(token));
        if(row==null) throw new IllegalArgumentException("办理任务不存在或无权访问");
        return item(row);
    }
    /** 下载本人办理任务中的材料。
     * @param token 当前企业用户会话令牌
     * @param id 办理任务 ID
     * @param materialId 材料 ID
     * @return 下载所需的文件名、媒体类型和正文
     */
    public ApplyTaskMapper.Content download(String token,String id,long materialId) {
        if(mapper.find(id,owner(token))==null) throw new IllegalArgumentException("办理任务不存在或无权访问");
        var content=mapper.content(id,materialId);
        if(content==null) throw new IllegalArgumentException("材料不存在");
        return content;
    }
    /** 创建或恢复当前企业用户的编辑中草稿。
     * @param token 当前企业用户会话令牌
     * @return 当前编辑中任务
     */
    @Transactional
    public ApplyTaskItem create(String token) {
        long owner=lockOwner(token);
        var previous=mapper.latestForUpdate(owner);
        if(previous!=null && "editing".equals(previous.status())) return item(previous);
        var user=users.lockEnterpriseUser(owner);
        var apply=user.applyId()==null ? null : users.lockApply(user.applyId());
        if(user.enterpriseVerified() || (apply!=null && Set.of("pending","processing").contains(apply.status())))
            throw new IllegalArgumentException("已有待审核申请或已核验企业，请查看申请记录或联系园区");
        var profile=settlement.getProfile(token);
        var payload=new SettlementApplyRequest(profile.enterpriseName(),profile.contactName(),profile.phone(),"","","","");
        String id=UUID.randomUUID().toString();
        mapper.insert(id,owner,encode(payload));
        return item(mapper.lock(id,owner));
    }
    private ApplyTaskMapper.Row editing(String token,String id,int expectedRevision) {
        long owner=lockOwner(token);
        var row=mapper.lock(id,owner);
        if(row==null) throw new IllegalArgumentException("办理任务不存在或无权访问");
        if(!"editing".equals(row.status())) throw new IllegalArgumentException("申请已提交，请刷新办理进度");
        if(row.revision()!=expectedRevision) throw new IllegalArgumentException("任务已在其他页面更新，请重新加载后继续");
        return row;
    }
    /** 保存草稿信息，并校验任务版本。
     * @param token 当前企业用户会话令牌
     * @param id 办理任务 ID
     * @param request 申请表单和任务版本
     * @return 更新后的任务
     */
    @Transactional
    public ApplyTaskItem save(String token,String id,ApplyTaskItem.SaveRequest request) {
        var row=editing(token,id,request.expectedRevision());
        if(request.payload()==null) throw new IllegalArgumentException("申请信息不能为空");
        String value=encode(request.payload());
        if(value.length()>12000) throw new IllegalArgumentException("申请信息过长");
        mapper.save(id,value);
        return item(mapper.lock(id,row.ownerUserId()));
    }
    /** 保存材料、识别结果并递增任务版本。
     * @param token 当前企业用户会话令牌
     * @param id 办理任务 ID
     * @param revision 页面读取的任务版本
     * @param category 材料类别
     * @param file 上传文件
     * @return 更新后的任务
     * @throws IOException 读取上传文件失败时抛出
     */
    @Transactional
    public ApplyTaskItem upload(String token,String id,int revision,String category,MultipartFile file) throws IOException {
        var row=editing(token,id,revision);
        if(!Set.of("business_license","legal_id","industry_qualification","other").contains(category))
            throw new IllegalArgumentException("请选择有效的材料类别");
        ApplyMaterialService.validateMaterial(file.getOriginalFilename(),file.getSize(),file.getContentType(),mapper.lockMaterials(id).size());
        byte[] bytes=file.getBytes();
        var result=recognition.recognize(bytes,file.getContentType());
        var values=new HashMap<String,Object>();
        values.put("taskId",id); values.put("fileName",file.getOriginalFilename());
        values.put("mimeType",file.getContentType()); values.put("sizeBytes",file.getSize());
        values.put("content",bytes); values.put("category",category);
        values.put("recognitionStatus",result.status()); values.put("suggestedEnterpriseName",result.enterpriseName());
        mapper.insertMaterial(values); mapper.touch(id);
        return item(mapper.lock(id,row.ownerUserId()));
    }
    /** 删除草稿中的一项材料，并递增任务版本。
     * @param token 当前企业用户会话令牌
     * @param id 办理任务 ID
     * @param materialId 材料 ID
     * @param revision 页面读取的任务版本
     * @return 更新后的任务
     */
    @Transactional
    public ApplyTaskItem remove(String token,String id,long materialId,int revision) {
        var row=editing(token,id,revision);
        mapper.deleteMaterial(id,materialId); mapper.touch(id);
        return item(mapper.lock(id,row.ownerUserId()));
    }
    /** 仅删除本人未提交草稿；与提交和上传共用锁序及版本校验。
     * @param token 当前企业用户会话令牌
     * @param id 办理任务 ID
     * @param expectedRevision 页面读取的任务版本
     */
    @Transactional
    public void deleteDraft(String token, String id, int expectedRevision) {
        var row = editing(token, id, expectedRevision);
        mapper.deleteMaterials(id);
        mapper.deleteDraft(id, row.ownerUserId());
    }
    /** 校验版本与确认状态后创建正式申请；已提交任务可安全重试。
     * @param token 当前企业用户会话令牌
     * @param id 办理任务 ID
     * @param request 提交版本和用户确认状态
     * @return 已提交任务及正式申请信息
     */
    @Transactional
    public ApplyTaskItem submit(String token,String id,ApplyTaskItem.SubmitRequest request) {
        long owner=lockOwner(token);
        var row=mapper.lock(id,owner);
        if(row==null) throw new IllegalArgumentException("办理任务不存在或无权访问");
        // 响应丢失重试复用已有申请，不重复创建或复制材料。
        if("submitted".equals(row.status())) return item(row);
        if(row.revision()!=request.expectedRevision()) throw new IllegalArgumentException("任务已更新，请重新加载并核对");
        if(!request.confirmed()) throw new IllegalArgumentException("请先核对申请信息和材料并确认提交");
        var payload=decode(row.payload());
        if(blank(payload.enterpriseName()) || blank(payload.contactName()) || blank(payload.contactPhone()))
            throw new IllegalArgumentException("请填写企业名称、联系人和联系电话");
        var result=settlement.submitApply(token,payload);
        mapper.attach(id,result.applyId(),owner);
        mapper.submitted(id,result.applyId(),result.applyNo());
        return item(mapper.lock(id,owner));
    }
    private boolean blank(String value) { return value==null || value.isBlank(); }
    private ApplyTaskItem item(ApplyTaskMapper.Row row) {
        return new ApplyTaskItem(row.id(),row.status(),row.revision(),decode(row.payload()),row.applyId(),row.applyNo(),mapper.materials(row.id()));
    }
    private String encode(SettlementApplyRequest value) {
        try { return json.writeValueAsString(value); }
        catch(JsonProcessingException e) { throw new IllegalArgumentException("申请信息格式错误"); }
    }
    private SettlementApplyRequest decode(String value) {
        try { return json.readValue(value,SettlementApplyRequest.class); }
        catch(JsonProcessingException e) { throw new IllegalStateException("申请草稿读取失败"); }
    }
}
