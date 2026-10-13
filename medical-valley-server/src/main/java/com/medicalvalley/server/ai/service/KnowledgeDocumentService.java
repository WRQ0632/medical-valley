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

    public record Preview(KnowledgeDocument document, List<KnowledgeChunk> chunks) {}

    public PageResponse<KnowledgeDocument> list(int page, int pageSize) {
        if (page < 1 || page > 100_000 || pageSize < 1 || pageSize > 100) {
            throw new IllegalArgumentException("页码或每页数量不合法");
        }
        return PageResponse.of(mapper.list((page - 1) * pageSize, pageSize), mapper.count(), page, pageSize);
    }

    public Preview preview(long id) {
        return new Preview(require(id), mapper.chunks(id));
    }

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

    /** 元数据修改先回到草稿，管理员预览后重新发布。 */
    @Transactional
    public KnowledgeDocument update(long id, KnowledgeDocumentRequest request) {
        require(id);
        mapper.update(id, new KnowledgeDocumentRequest(request.title().trim(), request.category().trim(),
            request.version().trim(), request.visibility()));
        knowledgeService.invalidateAfterCommit();
        return require(id);
    }

    @Transactional
    public KnowledgeDocument status(long id, String status) {
        if (!List.of("published", "disabled").contains(status)) throw new IllegalArgumentException("无效的发布状态");
        var document = require(id);
        if ("published".equals(status)) mapper.retirePrevious(id, document.title(), document.visibility());
        mapper.setStatus(id, status);
        knowledgeService.invalidateAfterCommit();
        return require(id);
    }

    @Transactional
    public void delete(long id) {
        require(id);
        mapper.delete(id);
        knowledgeService.invalidateAfterCommit();
    }

    public KnowledgeDocument require(long id) {
        KnowledgeDocument document = mapper.get(id);
        if (document == null) throw new IllegalArgumentException("知识文档不存在");
        return document;
    }

    public byte[] original(long id) {
        require(id);
        return mapper.original(id).content();
    }
}
