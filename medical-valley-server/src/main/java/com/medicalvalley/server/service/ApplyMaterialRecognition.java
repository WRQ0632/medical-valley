package com.medicalvalley.server.service;

import java.io.IOException;
import java.util.regex.Pattern;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

/** 纯本地文本 PDF 提取；不执行 OCR、不请求模型，候选值必须人工核对。 */
@Component
public class ApplyMaterialRecognition {
    /** 本地文本提取状态及可供人工核对的企业名称候选值。 */
    public record Result(String status, String enterpriseName) {}
    private static final Pattern NAME = Pattern.compile("(?:企业名称|名称)[\\s：:]*([^\\n\\r]{2,100})");

    /** 仅从符合条件的 PDF 提取文本候选，不调用 OCR 或模型服务。 */
    public Result recognize(byte[] bytes, String mimeType) {
        if (!"application/pdf".equals(mimeType)) return new Result("manual_required", null);
        try (var doc = Loader.loadPDF(bytes)) {
            if (doc.isEncrypted() || doc.getNumberOfPages() > 20) return new Result("manual_required", null);
            var stripper = new PDFTextStripper();
            stripper.setEndPage(Math.min(5, doc.getNumberOfPages()));
            String text = stripper.getText(doc);
            if (text.isBlank()) return new Result("manual_required", null);
            var match = NAME.matcher(text);
            return new Result("text_extracted", match.find() ? match.group(1).trim() : null);
        } catch (IOException | RuntimeException e) {
            return new Result("manual_required", null);
        }
    }
}
