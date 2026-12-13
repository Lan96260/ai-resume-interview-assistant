package com.example.ai_interview.resume;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * M2 A1 验收项：双栏布局检测。
 * 规则：每行按 x 分簇，若存在 ≥45pt 的栏间缝隙即视为双簇行；
 * 双簇行占全部行 ≥35%（且行数 ≥6）→ 判定疑似双栏并产生 parseWarning。
 */
class TwoColumnDetectionTest {

    private final ParseService parseService = new ParseService("target/parse-test-uploads");

    @Test
    void detectsTwoColumnPdf() throws Exception {
        byte[] pdf = buildPdf(true);
        boolean two = parseService.detectTwoColumn(LoaderLoad(pdf));
        assertTrue(two, "左右两栏布局应被识别为双栏");
    }

    @Test
    void singleColumnPassesClean() throws Exception {
        byte[] pdf = buildPdf(false);
        boolean two = parseService.detectTwoColumn(LoaderLoad(pdf));
        assertFalse(two, "单栏文本不应误报双栏");
    }

    private PDDocument LoaderLoad(byte[] bytes) throws Exception {
        return org.apache.pdfbox.Loader.loadPDF(bytes);
    }

    /**
     * true=左右两栏（左列 x=50，右列 x=320，栏间缝隙远超 45pt）；
     * false=单栏（仅一列 x=50）。
     */
    private byte[] buildPdf(boolean twoColumn) throws Exception {
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            float y = 700;
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                for (int row = 0; row < 8; row++) {
                    cs.beginText();
                    cs.newLineAtOffset(50, y);
                    cs.showText("Education at college");
                    cs.endText();
                    if (twoColumn) {
                        cs.beginText();
                        cs.newLineAtOffset(320, y);
                        cs.showText("Work experience");
                        cs.endText();
                    }
                    y -= 24;
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        } finally {
            // PDDocument 已通过 try-with-resources 管理
        }
    }
}