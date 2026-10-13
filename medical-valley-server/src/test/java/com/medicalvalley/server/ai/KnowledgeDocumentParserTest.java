package com.medicalvalley.server.ai;

import com.medicalvalley.server.ai.service.KnowledgeDocumentParser;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class KnowledgeDocumentParserTest {
    private final KnowledgeDocumentParser parser = new KnowledgeDocumentParser();

    @Test void markdownPreservesSectionsAndDoesNotTruncateLongContent() {
        String text = "# 装修管理\n" + "装修办理流程。".repeat(500) + "\n# 退款条件\n验收合格后退还。";
        var chunks = parser.parse("guide.md", text.getBytes(StandardCharsets.UTF_8));
        assertTrue(chunks.size() > 2);
        assertTrue(chunks.stream().allMatch(c -> c.text().length() <= 1200));
        assertEquals("退款条件", chunks.get(chunks.size() - 1).location());
        assertTrue(chunks.get(chunks.size() - 1).text().contains("验收合格"));
    }
    @Test void docxExtractsHeadingsAndTableParagraphs() throws Exception {
        byte[] bytes = docx("""
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>
            <w:p><w:pPr><w:pStyle w:val="Heading1"/></w:pPr><w:r><w:t>收费标准</w:t></w:r></w:p>
            <w:tbl><w:tr><w:tc><w:p><w:r><w:t>停车费：100元</w:t></w:r></w:p></w:tc></w:tr></w:tbl>
            </w:body></w:document>
            """);
        var parts = parser.parse("fees.docx", bytes);
        assertEquals("收费标准", parts.get(0).location());
        assertTrue(parts.get(0).text().contains("停车费：100元"));
    }
    @Test void docxRejectsExternalEntities() throws Exception {
        byte[] bytes = docx("<!DOCTYPE x [<!ENTITY e SYSTEM 'file:///etc/passwd'>]><x>&e;</x>");
        assertThrows(IllegalArgumentException.class, () -> parser.parse("bad.docx", bytes));
    }
    @Test void pdfKeepsPageNumbers() throws Exception {
        try (var document = new PDDocument(); var out = new ByteArrayOutputStream()) {
            for (String text : new String[]{"First page policy", "Second page policy"}) {
                var page = new PDPage(); document.addPage(page);
                try (var stream = new PDPageContentStream(document, page)) {
                    stream.beginText(); stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                    stream.newLineAtOffset(40, 700); stream.showText(text); stream.endText();
                }
            }
            document.save(out);
            var parts = parser.parse("guide.pdf", out.toByteArray());
            assertEquals("第 1 页", parts.get(0).location());
            assertEquals("第 2 页", parts.get(1).location());
            assertTrue(parts.get(1).text().contains("Second page"));
        }
    }
    @Test void blankPdfAndInvalidFilesAreRejected() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> parser.parse("bad.exe", new byte[]{1}));
        assertThrows(IllegalArgumentException.class, () -> parser.parse("bad.txt", new byte[]{(byte) 0xff}));
        assertThrows(IllegalArgumentException.class, () -> parser.parse("empty.md", new byte[0]));
        assertThrows(IllegalArgumentException.class, () -> parser.parse("large.txt", new byte[5 * 1024 * 1024 + 1]));
        try (var document = new PDDocument(); var out = new ByteArrayOutputStream()) {
            document.addPage(new PDPage()); document.save(out);
            var error = assertThrows(IllegalArgumentException.class, () -> parser.parse("scan.pdf", out.toByteArray()));
            assertTrue(error.getMessage().contains("扫描 PDF"));
        }
    }
    private byte[] docx(String xml) throws Exception {
        var out = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry("word/document.xml"));
            zip.write(xml.getBytes(StandardCharsets.UTF_8)); zip.closeEntry();
        }
        return out.toByteArray();
    }
}
