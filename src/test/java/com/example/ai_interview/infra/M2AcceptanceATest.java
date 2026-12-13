package com.example.ai_interview.infra;

import com.example.ai_interview.resume.ParseService;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * M2 A1 验收项：上传 PDF → 5 秒内返回解析文本 + 双栏告警。
 * 用自造双栏 PDF 做端到端断言（解析耗时 + 文本 + parseWarning）。
 */
class M2AcceptanceATest {

    private ParseService parseService;

    @BeforeEach
    void setUp() {
        parseService = new ParseService("target/parse-test-uploads");
    }

    @Test
    void parseTwoColumnPdfWithin5sWithWarning() throws Exception {
        byte[] pdfBytes;
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            float y = 700;
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                for (int row = 0; row < 10; row++) {
                    cs.beginText();
                    cs.newLineAtOffset(50, y);
                    cs.showText("Project at company A");
                    cs.endText();
                    cs.beginText();
                    cs.newLineAtOffset(330, y);
                    cs.showText("Work experience B");
                    cs.endText();
                    y -= 24;
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            pdfBytes = out.toByteArray();
        }

        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.pdf", "application/pdf", pdfBytes);

        long start = System.currentTimeMillis();
        ParseService.ParseResult result = parseService.parse(file);
        long elapsed = System.currentTimeMillis() - start;

        assertTrue(elapsed < 5000, "PDF 解析应 5 秒内完成，实际 " + elapsed + "ms");
        assertNotNull(result.rawText(), "应返回解析文本");
        assertTrue(result.rawText().contains("Project at company A"), "解析文本应含左栏文字，实际: " + result.rawText());
        assertNotNull(result.parseWarning(), "双栏布局应产生 parseWarning");
        assertTrue(result.parseWarning().contains("双栏"), "告警应提及双栏，实际: " + result.parseWarning());
    }
}