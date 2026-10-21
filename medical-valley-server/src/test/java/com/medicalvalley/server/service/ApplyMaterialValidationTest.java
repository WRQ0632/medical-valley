package com.medicalvalley.server.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** ApplyMaterialService 材料校验的纯单元测试（静态校验，不依赖数据库）。 */
class ApplyMaterialValidationTest {

    @Test void blankFileNameOrEmptyContentRejected() {
        var nullName = assertThrows(IllegalArgumentException.class,
            () -> ApplyMaterialService.validateMaterial(null, 1, "application/pdf", 0));
        assertEquals("文件不能为空", nullName.getMessage());
        var blankName = assertThrows(IllegalArgumentException.class,
            () -> ApplyMaterialService.validateMaterial("  ", 1, "application/pdf", 0));
        assertEquals("文件不能为空", blankName.getMessage());
        var emptyContent = assertThrows(IllegalArgumentException.class,
            () -> ApplyMaterialService.validateMaterial("营业执照.pdf", 0, "application/pdf", 0));
        assertEquals("文件不能为空", emptyContent.getMessage());
    }

    @Test void oversizedFileRejected() {
        var error = assertThrows(IllegalArgumentException.class,
            () -> ApplyMaterialService.validateMaterial("营业执照.pdf", 5 * 1024 * 1024 + 1L, "application/pdf", 0));
        assertEquals("文件大小不能超过 5 MB", error.getMessage());
    }

    @Test void disallowedExtensionOrMimeRejected() {
        // 扩展名不符
        var badExtension = assertThrows(IllegalArgumentException.class,
            () -> ApplyMaterialService.validateMaterial("营业执照.txt", 10, "text/plain", 0));
        assertEquals("仅支持 PDF、JPG、PNG 格式", badExtension.getMessage());
        // 扩展名相符但 MIME 不符
        var badMime = assertThrows(IllegalArgumentException.class,
            () -> ApplyMaterialService.validateMaterial("营业执照.pdf", 10, "text/plain", 0));
        assertEquals("仅支持 PDF、JPG、PNG 格式", badMime.getMessage());
        // 扩展名与 MIME 均不在允许范围（gif）
        var mismatch = assertThrows(IllegalArgumentException.class,
            () -> ApplyMaterialService.validateMaterial("营业执照.gif", 10, "image/gif", 0));
        assertEquals("仅支持 PDF、JPG、PNG 格式", mismatch.getMessage());
        // 无扩展名
        var noExtension = assertThrows(IllegalArgumentException.class,
            () -> ApplyMaterialService.validateMaterial("营业执照", 10, "application/pdf", 0));
        assertEquals("仅支持 PDF、JPG、PNG 格式", noExtension.getMessage());
    }

    @Test void tooManyMaterialsRejected() {
        var error = assertThrows(IllegalArgumentException.class,
            () -> ApplyMaterialService.validateMaterial("营业执照.pdf", 10, "application/pdf", 5));
        assertEquals("每份申请最多上传 5 份材料", error.getMessage());
    }

    @Test void validFilesPassIncludingBoundarySizeAndCase() {
        // 边界大小与大小写不敏感
        ApplyMaterialService.validateMaterial("营业执照.PDF", 5 * 1024 * 1024L, "Application/PDF", 4);
        ApplyMaterialService.validateMaterial("现场照片.jpg", 1024, "image/jpeg", 0);
        ApplyMaterialService.validateMaterial("现场照片.jpeg", 1024, "image/jpeg", 0);
        ApplyMaterialService.validateMaterial("现场照片.png", 1024, "image/png", 0);
    }
}
