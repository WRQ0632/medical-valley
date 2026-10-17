package com.medicalvalley.server.service;

import java.io.ByteArrayOutputStream;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ApplyMaterialRecognitionTest {
    ApplyMaterialRecognition parser=new ApplyMaterialRecognition();
    @Test void imagesAndBrokenFilesRequireManualReview() {
        assertEquals("manual_required",parser.recognize(new byte[]{1,2},"image/png").status());
        assertEquals("manual_required",parser.recognize(new byte[]{1,2},"application/pdf").status());
    }
    @Test void scannedPdfIsNotClaimedToBeRecognized() throws Exception {
        try(var doc=new PDDocument(); var out=new ByteArrayOutputStream()) {
            doc.addPage(new PDPage()); doc.save(out);
            assertEquals("manual_required",parser.recognize(out.toByteArray(),"application/pdf").status());
        }
    }
    @Test void textPdfExtractsLocally() throws Exception {
        try(var doc=new PDDocument(); var out=new ByteArrayOutputStream()) {
            var page=new PDPage(); doc.addPage(page);
            try(var text=new PDPageContentStream(doc,page)) {
                text.beginText(); text.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA),12);
                text.newLineAtOffset(50,700); text.showText("Business license test"); text.endText();
            }
            doc.save(out);
            assertEquals("text_extracted",parser.recognize(out.toByteArray(),"application/pdf").status());
        }
    }
}
