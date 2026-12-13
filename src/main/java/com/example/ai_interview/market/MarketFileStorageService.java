package com.example.ai_interview.market;

import com.example.ai_interview.common.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * 市场聊天文件存储：uploads/chat/{yyyyMMdd}/{uuid}.{ext}，URL=/files/chat/...
 * 仅允许图片与常见文档，10MB 上限由 spring.servlet.multipart 全局控制。
 */
@Service
public class MarketFileStorageService {

    private static final Logger log = LoggerFactory.getLogger(MarketFileStorageService.class);

    private static final String[] IMAGE_EXTS = {"jpg", "jpeg", "png", "gif", "webp", "bmp"};
    private static final String[] FILE_EXTS = {"pdf", "doc", "docx", "txt", "xls", "xlsx", "ppt", "pptx"};

    private final Path baseDir;

    public MarketFileStorageService(@Value("${app.upload.dir:./uploads}") String uploadDir) {
        this.baseDir = Paths.get(uploadDir).toAbsolutePath().normalize().resolve("chat");
    }

    /** 判断文件是否为图片类型（用于 message.type=image）。 */
    public boolean isImage(MultipartFile file) {
        String ext = extOf(file.getOriginalFilename());
        for (String e : IMAGE_EXTS) {
            if (e.equals(ext)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 保存聊天附件，返回 {url, fileName, fileSize, ext}。
     */
    public StoredFile save(MultipartFile file) {
        String original = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        String ext = extOf(original);
        boolean allowed = false;
        for (String e : IMAGE_EXTS) {
            if (e.equals(ext)) {
                allowed = true;
                break;
            }
        }
        if (!allowed) {
            for (String e : FILE_EXTS) {
                if (e.equals(ext)) {
                    allowed = true;
                    break;
                }
            }
        }
        if (!allowed) {
            throw BizException.param("仅支持图片或常见文档（pdf/word/txt/excel/ppt）");
        }

        String day = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String name = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        Path target = baseDir.resolve(day).resolve(name);
        try {
            Files.createDirectories(target.getParent());
            Files.copy(file.getInputStream(), target);
        } catch (IOException e) {
            log.error("market chat file save failed: {}", target, e);
            throw BizException.server("附件保存失败");
        }
        StoredFile sf = new StoredFile();
        sf.url = "/files/chat/" + day + "/" + name;
        sf.fileName = original;
        sf.fileSize = file.getSize();
        sf.ext = ext;
        return sf;
    }

    private String extOf(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "";
        }
        String e = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();
        return e.replaceAll("[^a-z0-9]", "");
    }

    /** 已保存附件的元信息。 */
    public static class StoredFile {

        private String url;
        private String fileName;
        private long fileSize;
        private String ext;

        public String getUrl() {
            return url;
        }

        public String getFileName() {
            return fileName;
        }

        public long getFileSize() {
            return fileSize;
        }

        public String getExt() {
            return ext;
        }
    }
}