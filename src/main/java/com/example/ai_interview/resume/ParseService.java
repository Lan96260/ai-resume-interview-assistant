package com.example.ai_interview.resume;

import com.example.ai_interview.common.BizException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * 简历解析服务（M2 A1 验收项）。
 * <ul>
 *   <li>PDF：PDFBox 3.x 解析文本，并做双栏布局检测（生成 parseWarning）</li>
 *   <li>DOCX：POI 5.x 提取段落文本，docx 排版为线性布局不做双栏告警</li>
 * </ul>
 */
@Service
public class ParseService {

    private static final Logger log = LoggerFactory.getLogger(ParseService.class);

    /** 每行分组的容差（y 坐标以 3pt 分桶） */
    private static final float LINE_EPSILON = 3.0f;
    /** 同一段落内相邻字间隙阈值：小于该值视为连续（词间距），大于该值视为两栏缝隙 */
    private static final float COLUMN_GAP_THRESHOLD = 45.0f;
    /** 判定双栏所需的最小行数，避免短文本误报 */
    private static final int MIN_LINES = 6;
    /** 具有双栏特征（一行两簇）的行占全部行的比例阈值 */
    private static final double TWO_COLUMN_RATIO = 0.35;

    private final Path uploadDir;

    public ParseService(@Value("${app.upload.dir:./uploads}") String uploadDir) {
        this.uploadDir = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    public record ParseResult(String rawText, int pageCount, String parseWarning) {
    }

    /**
     * 解析上传文件并返回文本；不落盘（由上层决定是否保存）。
     */
    public ParseResult parse(MultipartFile file) {
        String originalName = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String lower = originalName.toLowerCase();
        if (lower.endsWith(".pdf")) {
            return parsePdf(file);
        }
        if (lower.endsWith(".docx")) {
            return parseDocx(file);
        }
        throw BizException.param("仅支持 pdf / docx 文件（当前文件名: " + originalName + "）");
    }

    private ParseResult parsePdf(MultipartFile file) {
        try (InputStream in = file.getInputStream(); PDDocument doc = Loader.loadPDF(in.readAllBytes())) {
            // 先用默认 stripper 拿全文用于返回
            PDFTextStripper textStripper = new PDFTextStripper();
            String text = textStripper.getText(doc);
            String warning = detectTwoColumn(doc) ? "检测到疑似双栏布局，请核对文字顺序" : null;
            return new ParseResult(text, doc.getNumberOfPages(), warning);
        } catch (IOException e) {
            log.error("pdf parse failed: {}", e.getMessage());
            throw BizException.param("PDF 解析失败，请确认文件未损坏");
        }
    }

    private ParseResult parseDocx(MultipartFile file) {
        try (InputStream in = file.getInputStream(); XWPFDocument doc = new XWPFDocument(in)) {
            String text;
            try (XWPFWordExtractor extractor = new XWPFWordExtractor(doc)) {
                text = extractor.getText();
            }
            return new ParseResult(text, 1, null);
        } catch (IOException e) {
            log.error("docx parse failed: {}", e.getMessage());
            throw BizException.param("DOCX 解析失败，请确认文件未损坏");
        }
    }

    /**
     * 双栏检测：按 y 坐标把字符分行，再统计每行内是否出现两簇文本（中间有明显缝隙）。
     * 若超过 35% 的行呈现"一行两簇"特征，判定为疑似双栏。
     */
    boolean detectTwoColumn(PDDocument doc) throws IOException {
        List<List<CharBox>> lines = collectCharBoxes(doc);
        if (lines.size() < MIN_LINES) {
            return false;
        }
        int multi = 0;
        for (List<CharBox> line : lines) {
            if (hasTwoClusters(line)) {
                multi++;
            }
        }
        boolean two = (double) multi / lines.size() >= TWO_COLUMN_RATIO;
        log.info("two-column detection: multi={}/{} -> {}", multi, lines.size(), two);
        return two;
    }

    private List<List<CharBox>> collectCharBoxes(PDDocument doc) throws IOException {
        List<CharBox> boxes = new ArrayList<>();
        PDFTextStripper stripper = new PDFTextStripper() {
            @Override
            protected void writeString(String text, List<TextPosition> textPositions) {
                for (TextPosition p : textPositions) {
                    if (!p.getUnicode().isBlank()) {
                        boxes.add(new CharBox(p.getYDirAdj(), p.getXDirAdj(), p.getXDirAdj() + p.getWidthDirAdj()));
                    }
                }
            }
        };
        stripper.setSortByPosition(true);
        stripper.getText(doc);

        // 按 y 分桶排序
        List<Float> ys = new ArrayList<>();
        for (CharBox b : boxes) {
            float key = bucket(b.y);
            boolean found = false;
            for (Float y : ys) {
                if (Math.abs(y - key) < LINE_EPSILON) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                ys.add(key);
            }
        }
        Collections.sort(ys);
        List<List<CharBox>> lines = new ArrayList<>();
        for (Float y : ys) {
            List<CharBox> line = new ArrayList<>();
            for (CharBox b : boxes) {
                if (Math.abs(bucket(b.y) - y) < LINE_EPSILON) {
                    line.add(b);
                }
            }
            if (!line.isEmpty()) {
                line.sort((a, b) -> Float.compare(a.x0, b.x0));
                lines.add(line);
            }
        }
        return lines;
    }

    private float bucket(float y) {
        return Math.round(y / LINE_EPSILON) * LINE_EPSILON;
    }

    /**
     * 判断一行内是否存在两簇文本：按 x 排序后，若某个相邻间隙大于阈值，则视为两栏缝隙。
     */
    private boolean hasTwoClusters(List<CharBox> line) {
        for (int i = 1; i < line.size(); i++) {
            float gap = line.get(i).x0 - line.get(i - 1).x1;
            if (gap >= COLUMN_GAP_THRESHOLD) {
                return true;
            }
        }
        return false;
    }

    /** 保存文件到上传目录，返回存储相对路径 */
    public String save(MultipartFile file, String type) {
        try {
            Files.createDirectories(uploadDir);
            String ext = type.equals("pdf") ? ".pdf" : ".docx";
            String name = UUID.randomUUID().toString().replace("-", "") + ext;
            Path target = uploadDir.resolve(name).normalize();
            file.transferTo(target);
            return target.toString();
        } catch (Exception e) {
            log.error("save upload file failed: {}", e.getMessage());
            throw BizException.server("文件保存失败: " + e.getMessage());
        }
    }

    /** 删除已保存的上传文件（失败不影响主流程）。 */
    public void deleteSaved(String storedPath) {
        try {
            if (storedPath == null || storedPath.isBlank()) {
                return;
            }
            Path target = Paths.get(storedPath).normalize();
            if (target.startsWith(uploadDir) && Files.exists(target)) {
                Files.deleteIfExists(target);
            }
        } catch (Exception e) {
            log.warn("delete upload file failed: {} -> {}", storedPath, e.getMessage());
        }
    }

    private record CharBox(float y, float x0, float x1) {
    }
}