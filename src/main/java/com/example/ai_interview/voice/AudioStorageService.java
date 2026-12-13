package com.example.ai_interview.voice;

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

/**
 * 语音音频存储（文档 5.5 节）。
 * <ul>
 *   <li>TTS 合成音频：uploads/audio/questions/{qid}.{ext}，URL=/files/audio/questions/{qid}.{ext}</li>
 *   <li>用户录音：uploads/audio/answers/{qid}.{ext}，URL=/files/audio/answers/{qid}.{ext}</li>
 * </ul>
 */
@Service
public class AudioStorageService {

    private static final Logger log = LoggerFactory.getLogger(AudioStorageService.class);

    private final Path baseDir;

    public AudioStorageService(@Value("${app.upload.dir:./uploads}") String uploadDir) {
        this.baseDir = Paths.get(uploadDir).toAbsolutePath().normalize().resolve("audio");
    }

    /** 保存 TTS 合成的题目音频，返回可访问 URL。 */
    public String saveQuestionAudio(Long questionId, byte[] audio, String ext) {
        String safeExt = ext == null ? "mp3" : ext;
        save(questionDir().resolve(questionId + "." + safeExt), audio);
        return "/files/audio/questions/" + questionId + "." + safeExt;
    }

    /** 保存用户上传的作答录音，返回可访问 URL。 */
    public String saveAnswerAudio(Long questionId, MultipartFile file) {
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String ext = extOf(original);
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw BizException.param("读取录音文件失败");
        }
        save(answerDir().resolve(questionId + "." + ext), bytes);
        return "/files/audio/answers/" + questionId + "." + ext;
    }

    public String extOf(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "wav";
        }
        String e = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();
        if (e.matches("wav|mp3|webm|m4a|ogg|pcm")) {
            return e;
        }
        return "wav";
    }

    private void save(Path target, byte[] bytes) {
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, bytes);
        } catch (IOException e) {
            log.error("audio save failed: {}", target, e);
            throw BizException.model("音频保存失败");
        }
    }

    private Path questionDir() {
        return baseDir.resolve("questions");
    }

    private Path answerDir() {
        return baseDir.resolve("answers");
    }
}