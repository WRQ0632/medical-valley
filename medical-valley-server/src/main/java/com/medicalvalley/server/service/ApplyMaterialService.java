package com.medicalvalley.server.service;

import com.medicalvalley.server.mapper.ApplyMaterialMapper;
import com.medicalvalley.server.mapper.ApplyQueries.LockedApply;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.settlement.ApplyMaterialItem;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * 入驻申请材料服务。
 * 企业在申请处于待审核/处理中时可上传补充材料（pdf/jpg/png），归属校验复用
 * SettlementService.requireApplyVisible（与 listApplies 同规则，禁止按名称兜底）。
 * 注：文件格式、大小与份数上限为实现自定的技术约束，非业务规则。
 */
@Service
public class ApplyMaterialService {

    private static final long MAX_FILE_BYTES = 5 * 1024 * 1024;
    private static final long MAX_MATERIALS_PER_APPLY = 5;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "jpg", "jpeg", "png");
    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
        "application/pdf", "image/jpeg", "image/png"
    );

    private final SettlementService settlementService;
    private final ApplyMaterialMapper applyMaterialMapper;
    private final ParkQueryMapper parkQueryMapper;

    public ApplyMaterialService(SettlementService settlementService, ApplyMaterialMapper applyMaterialMapper,
                                ParkQueryMapper parkQueryMapper) {
        this.settlementService = settlementService;
        this.applyMaterialMapper = applyMaterialMapper;
        this.parkQueryMapper = parkQueryMapper;
    }

    /**
     * 校验材料文件与份数上限（实现自定的技术约束，非业务规则）。
     *
     * @param fileName 文件名（含扩展名）
     * @param sizeBytes 文件大小（字节）
     * @param mimeType MIME 类型
     * @param currentCount 该申请已上传的份数
     * @throws IllegalArgumentException 文件为空、超过 5 MB、格式不符或份数已满时抛出
     */
    public static void validateMaterial(String fileName, long sizeBytes, String mimeType, long currentCount) {
        if (fileName == null || fileName.isBlank() || sizeBytes <= 0) {
            throw new IllegalArgumentException("文件不能为空");
        }
        if (sizeBytes > MAX_FILE_BYTES) {
            throw new IllegalArgumentException("文件大小不能超过 5 MB");
        }
        String extension = extensionOf(fileName);
        String normalizedMime = mimeType == null ? "" : mimeType.trim().toLowerCase(Locale.ROOT);
        if (!ALLOWED_EXTENSIONS.contains(extension) || !ALLOWED_MIME_TYPES.contains(normalizedMime)) {
            throw new IllegalArgumentException("仅支持 PDF、JPG、PNG 格式");
        }
        if (currentCount >= MAX_MATERIALS_PER_APPLY) {
            throw new IllegalArgumentException("每份申请最多上传 5 份材料");
        }
    }

    /**
     * 上传申请材料（仅申请待审核/处理中可补充；归属与 listApplies 同规则）。
     *
     * @param token 登录凭证
     * @param applyId 申请ID
     * @param file 材料文件
     * @return 材料元数据
     * @throws IllegalArgumentException 无权访问、状态不允许或校验失败时抛出
     * @throws IOException 文件读取失败时抛出
     */
    @Transactional
    public ApplyMaterialItem upload(String token, long applyId, MultipartFile file) throws IOException {
        settlementService.requireApplyVisible(token, applyId);
        // 与审批/删除路径共用申请行锁；锁后重查状态并在同一事务内计数、插入，避免并发超限。
        LockedApply lockedApply = parkQueryMapper.lockApply(applyId);
        if (lockedApply == null) {
            throw new IllegalArgumentException("入驻申请不存在");
        }
        if (!List.of("pending", "processing").contains(lockedApply.status())) {
            throw new IllegalArgumentException("当前申请状态不支持补充材料");
        }
        String fileName = file.getOriginalFilename();
        long currentCount = applyMaterialMapper.lockIdsByApplyId(applyId).size();
        validateMaterial(fileName, file.getSize(), file.getContentType(), currentCount);
        long ownerUserId = settlementService.getCurrentUser(token).enterpriseUserId();
        Map<String, Object> values = new HashMap<>();
        values.put("applyId", applyId);
        values.put("ownerUserId", ownerUserId);
        values.put("fileName", fileName.trim());
        values.put("mimeType", file.getContentType().trim());
        values.put("sizeBytes", file.getSize());
        values.put("content", file.getBytes());
        applyMaterialMapper.insert(values);
        Object generatedId = values.get("id");
        if (!(generatedId instanceof Number id)) {
            throw new IllegalStateException("申请材料保存失败");
        }
        return applyMaterialMapper.findById(id.longValue());
    }

    /**
     * 当前用户可见申请的补充材料列表。
     *
     * @param token 登录凭证
     * @param applyId 申请ID
     * @return 材料元数据列表
     */
    public List<ApplyMaterialItem> list(String token, long applyId) {
        settlementService.requireApplyVisible(token, applyId);
        return applyMaterialMapper.listByApplyId(applyId);
    }

    /**
     * 当前用户可见申请的材料下载。
     *
     * @param token 登录凭证
     * @param applyId 申请ID
     * @param materialId 材料ID
     * @return 材料元数据与二进制内容
     * @throws IllegalArgumentException 材料不存在或不属于该申请时抛出
     */
    public ApplyMaterialDownload download(String token, long applyId, long materialId) {
        settlementService.requireApplyVisible(token, applyId);
        return requireMaterial(applyId, materialId);
    }

    /** 管理端材料列表（归属不做企业端校验，权限由控制器层 apply:view 控制）。 */
    public List<ApplyMaterialItem> listForAdmin(long applyId) {
        return applyMaterialMapper.listByApplyId(applyId);
    }

    /** 管理端材料下载（归属不做企业端校验，权限由控制器层 apply:view 控制）。 */
    public ApplyMaterialDownload downloadForAdmin(long applyId, long materialId) {
        return requireMaterial(applyId, materialId);
    }

    private ApplyMaterialDownload requireMaterial(long applyId, long materialId) {
        ApplyMaterialItem meta = applyMaterialMapper.findById(materialId);
        ApplyMaterialMapper.MaterialContent file = applyMaterialMapper.content(materialId);
        if (meta == null || file == null || meta.applyId() != applyId) {
            throw new IllegalArgumentException("申请材料不存在");
        }
        return new ApplyMaterialDownload(meta, file.content());
    }

    private static String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).trim().toLowerCase(Locale.ROOT);
    }

    /** 材料下载内容（元数据 + 二进制）。 */
    public record ApplyMaterialDownload(ApplyMaterialItem meta, byte[] content) {}
}
