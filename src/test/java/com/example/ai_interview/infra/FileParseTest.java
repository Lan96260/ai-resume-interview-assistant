package com.example.ai_interview.infra;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * V6 验证：PDFBox 解析 PDF、POI 解析 DOCX（M1 验收项）。
 * 生成自造脱敏样本文件 → 解析 → 断言能提取文本。
 */
class FileParseTest {

    @Test
    void pdfboxParsesPdf() throws Exception {
        // 1. 自造一个含文本的 PDF 样本
        byte[] pdfBytes;
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                cs.newLineAtOffset(50, 700);
                cs.showText("Candidate: Zhang San");
                cs.newLine();
                cs.showText("Skill: Java, Spring Boot");
                cs.endText();
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            pdfBytes = out.toByteArray();
        }

        // 2. 解析并断言提取出文本（中文用 ASCII 规避字体问题，仅验证链路）
        try (PDDocument loaded = Loader.loadPDF(pdfBytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(loaded);
            assertTrue(text.contains("Candidate: Zhang San"), "PDF 应能提取出文本，实际: " + text);
        }
    }

    @Test
    void poiParsesDocx() throws Exception {
        // 1. 自造一个含文本的 DOCX 样本
        byte[] docxBytes;
        try (XWPFDocument doc = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFParagraph p = doc.createParagraph();
            XWPFRun run = p.createRun();
            run.setText("参与XX系统开发，负责核心模块，获好评。");
            doc.write(out);
            docxBytes = out.toByteArray();
        }

        // 2. 解析并断言提取出文本
        try (XWPFDocument loaded = new XWPFDocument(new java.io.ByteArrayInputStream(docxBytes))) {
            StringBuilder sb = new StringBuilder();
            for (XWPFParagraph para : loaded.getParagraphs()) {
                sb.append(para.getText());
            }
            String text = sb.toString();
            assertTrue(text.contains("核心模块"), "DOCX 应能提取出文本，实际: " + text);
            assertTrue(text.getBytes(StandardCharsets.UTF_8).length > 0);
        }
    }
}