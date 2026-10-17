package com.medicalvalley.server.ai.service;

import com.medicalvalley.server.ai.mapper.KnowledgeDocumentMapper;
import com.medicalvalley.server.ai.modules.*;
import com.medicalvalley.server.common.PageResponse;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * 管理知识文档的上传、预览、发布与删除，并在内容变更后安排索引失效。
 *
 * @author Medical Valley
 * @date 2026/10/16
 */
@Service
public class KnowledgeDocumentService {
    private final KnowledgeDocumentMapper mapper;
    private final KnowledgeDocumentParser parser;
    private final KnowledgeService knowledgeService;

    public KnowledgeDocumentService(KnowledgeDocumentMapper mapper, KnowledgeDocumentParser parser,
            KnowledgeService knowledgeService) {
        this.mapper = mapper;
        this.parser = parser;
        this.knowledgeService = knowledgeService;
    }

    /** 文档元数据及其已解析文本块。 */
    public record Preview(KnowledgeDocument document, List<KnowledgeChunk> chunks) {}

    /** 分页查询知识文档。
     * @param page 页码，从 1 开始
     * @param pageSize 每页条数
     * @return 文档分页结果
     */
    public PageResponse<KnowledgeDocument> list(int page, int pageSize) {
        if (page < 1 || page > 100_000 || pageSize < 1 || pageSize > 100) {
            throw new IllegalArgumentException("页码或每页数量不合法");
        }
        return PageResponse.of(mapper.list((page - 1) * pageSize, pageSize), mapper.count(), page, pageSize);
    }

    /** 查询文档及其文本块，供管理端预览。
     * @param id 文档 ID
     * @return 文档元数据和解析片段
     */
    public Preview preview(long id) {
        return new Preview(require(id), mapper.chunks(id));
    }

    /** 保存原文件和解析结果；新上传文档保持草稿状态。
     * @param file 原始文档
     * @param request 文档元数据
     * @return 已保存的草稿文档
     * @throws IOException 读取上传文件失败时抛出
     */
    @Transactional
    public KnowledgeDocument upload(MultipartFile file, KnowledgeDocumentRequest request) throws IOException {
        if (file.isEmpty() || file.getSize() > KnowledgeDocumentParser.MAX_FILE_BYTES) {
            throw new IllegalArgumentException("文件不能为空，大小不能超过 5 MB");
        }
        String filename = file.getOriginalFilename();
        if (filename == null || filename.isBlank()) throw new IllegalArgumentException("缺少文件名");
        filename = filename.replace('\\', '/');
        filename = filename.substring(filename.lastIndexOf('/') + 1);
        if (filename.length() > 255) throw new IllegalArgumentException("文件名过长");
        byte[] bytes = file.getBytes();
        var chunks = parser.parse(filename, bytes);
        var row = new HashMap<String, Object>();
        row.put("title", request.title().trim());
        row.put("category", request.category().trim());
        row.put("version", request.version().trim());
        row.put("visibility", request.visibility());
        row.put("filename", filename);
        row.put("fileSize", bytes.length);
        row.put("originalFile", bytes);
        row.put("chunkCount", chunks.size());
        mapper.insert(row);
        long id = ((Number) row.get("id")).longValue();
        for (int i = 0; i < chunks.size(); i++) {
            mapper.insertChunk(id, i + 1, chunks.get(i).location(), chunks.get(i).text());
        }
        return require(id);
    }

    /** 更新元数据并使文档回到草稿，管理员可预览后重新发布。
     * @param id 文档 ID
     * @param request 新的文档元数据
     * @return 更新后的草稿
     */
    @Transactional
    public KnowledgeDocument update(long id, KnowledgeDocumentRequest request) {
        require(id);
        mapper.update(id, new KnowledgeDocumentRequest(request.title().trim(), request.category().trim(),
            request.version().trim(), request.visibility()));
        knowledgeService.invalidateAfterCommit();
        return require(id);
    }

    /** 发布或停用文档，并在事务提交后安排知识索引刷新。
     * @param id 文档 ID
     * @param status 目标状态，仅允许已发布或已停用
     * @return 更新后的文档
     */
    @Transactional
    public KnowledgeDocument status(long id, String status) {
        if (!List.of("published", "disabled").contains(status)) throw new IllegalArgumentException("无效的发布状态");
        var document = require(id);
        if ("published".equals(status)) mapper.retirePrevious(id, document.title(), document.visibility());
        mapper.setStatus(id, status);
        knowledgeService.invalidateAfterCommit();
        return require(id);
    }

    /** 删除文档并在事务提交后安排知识索引刷新。
     * @param id 文档 ID
     */
    @Transactional
    public void delete(long id) {
        require(id);
        mapper.delete(id);
        knowledgeService.invalidateAfterCommit();
    }

    /** 按 ID 查询文档；不存在时抛出参数异常。
     * @param id 文档 ID
     * @return 对应文档
     */
    public KnowledgeDocument require(long id) {
        KnowledgeDocument document = mapper.get(id);
        if (document == null) throw new IllegalArgumentException("知识文档不存在");
        return document;
    }

    /** 读取文档原始文件内容。
     * @param id 文档 ID
     * @return 原始文件字节
     */
    public byte[] original(long id) {
        require(id);
        return mapper.original(id).content();
    }
}
