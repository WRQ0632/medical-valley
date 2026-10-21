package com.medicalvalley.server.ai.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipInputStream;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;
import org.w3c.dom.Element;

/**
 * 解析知识文档并按章节切分文本块。
 * 支持 PDF、DOCX、Markdown 与 UTF-8 TXT，并限制文件、解压内容和提取文本的大小。
 *
 * @author Medical Valley
 * @date 2026/10/16
 */
@Component
public class KnowledgeDocumentParser {
    public static final int MAX_FILE_BYTES = 5 * 1024 * 1024;
    private static final int MAX_TEXT_CHARS = 200_000;
    private static final int MAX_XML_BYTES = 20 * 1024 * 1024;
    private static final int CHUNK_SIZE = 1200;
    private static final int OVERLAP = 150;
    private static final String WORD_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main";

    /** 文档中的文本片段。 */
    public record Part(String location, String text) {}

    /**
     * 校验并解析上传文件，返回带章节位置的重叠文本块。
     *
     * @param filename 上传文件名，用于识别文档格式
     * @param bytes 文件内容
     * @return 按章节切分的文本块
     * @throws IllegalArgumentException 文件格式、大小或内容不符合要求时抛出
     */
    public List<Part> parse(String filename, byte[] bytes) {
        if (bytes.length == 0 || bytes.length > MAX_FILE_BYTES) {
            throw new IllegalArgumentException("文件不能为空，大小不能超过 5 MB");
        }
        String name = filename.toLowerCase(Locale.ROOT);
        try {
            List<Part> parts;
            if (name.endsWith(".pdf")) {
                parts = pdf(bytes);
            } else if (name.endsWith(".docx")) {
                parts = docx(bytes);
            } else if (name.endsWith(".md") || name.endsWith(".txt")) {
                parts = text(decode(bytes));
            } else {
                throw new IllegalArgumentException("仅支持 PDF、DOCX、Markdown 和 TXT 文件");
            }
            int size = parts.stream().mapToInt(p -> p.text().length()).sum();
            if (size == 0) {
                throw new IllegalArgumentException("未提取到文字；扫描 PDF 请先转换为含文字的文档");
            }
            if (size > MAX_TEXT_CHARS) {
                throw new IllegalArgumentException("文档文字超过 20 万字，请拆分后上传");
            }
            return split(parts);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("文件解析失败，请检查文件是否损坏、加密或格式不正确", e);
        }
    }

    private List<Part> pdf(byte[] bytes) throws IOException {
        try (var document = Loader.loadPDF(bytes)) {
            if (document.isEncrypted() || document.getNumberOfPages() > 200) {
                throw new IllegalArgumentException("PDF 不能加密，且不能超过 200 页");
            }
            var stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            List<Part> parts = new ArrayList<>();
            int size = 0;
            for (int page = 1; page <= document.getNumberOfPages(); page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                String content = stripper.getText(document).trim();
                size += content.length();
                if (size > MAX_TEXT_CHARS) {
                    throw new IllegalArgumentException("文档文字超过 20 万字，请拆分后上传");
                }
                if (!content.isBlank()) parts.add(new Part("第 " + page + " 页", content));
            }
            return parts;
        }
    }

    private List<Part> docx(byte[] bytes) throws Exception {
        byte[] xml = null;
        int total = 0;
        int entries = 0;
        try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (++entries > 2000) throw new IllegalArgumentException("DOCX 文件结构过于复杂");
                byte[] content = zip.readNBytes(MAX_XML_BYTES - total + 1);
                total += content.length;
                if (total > MAX_XML_BYTES) throw new IllegalArgumentException("DOCX 解压内容过大");
                if ("word/document.xml".equals(entry.getName())) xml = content;
            }
        }
        if (xml == null) throw new IllegalArgumentException("文件不是有效的 DOCX 文档");
        // 禁止 DTD 和外部实体，避免解析文档 XML 时读取外部资源。
        var factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        var document = factory.newDocumentBuilder().parse(new ByteArrayInputStream(xml));
        var paragraphs = document.getElementsByTagNameNS(WORD_NS, "p");
        List<Part> parts = new ArrayList<>();
        String section = "正文";
        for (int i = 0; i < paragraphs.getLength(); i++) {
            var paragraph = (Element) paragraphs.item(i);
            var texts = paragraph.getElementsByTagNameNS(WORD_NS, "t");
            StringBuilder text = new StringBuilder();
            for (int j = 0; j < texts.getLength(); j++) text.append(texts.item(j).getTextContent());
            String value = text.toString().trim();
            var styles = paragraph.getElementsByTagNameNS(WORD_NS, "pStyle");
            if (styles.getLength() > 0 && ((Element) styles.item(0)).getAttributeNS(WORD_NS, "val")
                    .toLowerCase(Locale.ROOT).startsWith("heading")) section = value;
            if (!value.isBlank()) parts.add(new Part(shortLocation(section), value));
        }
        return parts;
    }

    private String decode(byte[] bytes) throws CharacterCodingException {
        String value = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        if (value.indexOf('\0') >= 0) throw new IllegalArgumentException("TXT / Markdown 必须为 UTF-8 文本");
        return value.replace("\uFEFF", "");
    }

    private List<Part> text(String text) {
        List<Part> parts = new ArrayList<>();
        String location = "正文";
        StringBuilder body = new StringBuilder();
        for (String line : text.replace("\r\n", "\n").split("\n")) {
            if (line.matches("^#{1,6}\\s+.*")) {
                if (!body.toString().isBlank()) parts.add(new Part(location, body.toString().trim()));
                body.setLength(0);
                location = shortLocation(line.replaceFirst("^#{1,6}\\s+", ""));
            }
            body.append(line).append('\n');
        }
        if (!body.toString().isBlank()) parts.add(new Part(location, body.toString().trim()));
        return parts;
    }

    /** 合并同章节短段落，长段按有重叠的窗口切分；PDF 不跨页。 */
    private List<Part> split(List<Part> parts) {
        List<Part> merged = new ArrayList<>();
        for (Part part : parts) {
            if (!merged.isEmpty()) {
                Part last = merged.get(merged.size() - 1);
                if (last.location().equals(part.location()) && last.text().length() + part.text().length() + 2 <= CHUNK_SIZE) {
                    merged.set(merged.size() - 1, new Part(last.location(), last.text() + "\n\n" + part.text()));
                    continue;
                }
            }
            merged.add(part);
        }
        List<Part> chunks = new ArrayList<>();
        for (Part part : merged) {
            for (int start = 0; start < part.text().length();) {
                int end = Math.min(start + CHUNK_SIZE, part.text().length());
                chunks.add(new Part(part.location(), part.text().substring(start, end)));
                if (end == part.text().length()) break;
                start = end - OVERLAP;
            }
        }
        return List.copyOf(chunks);
    }

    private String shortLocation(String location) {
        return location.length() > 128 ? location.substring(0, 128) : location;
    }
}
