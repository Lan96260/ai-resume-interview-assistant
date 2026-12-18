package com.example.ai_interview.common;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ai_interview.interview.InterviewAnswer;
import com.example.ai_interview.interview.InterviewAnswerMapper;
import com.example.ai_interview.interview.InterviewQuestion;
import com.example.ai_interview.interview.InterviewQuestionMapper;
import com.example.ai_interview.interview.InterviewSession;
import com.example.ai_interview.interview.InterviewSessionMapper;
import com.example.ai_interview.market.MarketChatMessage;
import com.example.ai_interview.market.MarketChatMessageMapper;
import com.example.ai_interview.market.MarketConversation;
import com.example.ai_interview.market.MarketConversationMapper;
import com.example.ai_interview.resume.Resume;
import com.example.ai_interview.resume.ResumeMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;

/**
 * 受控文件访问：替代原先无鉴权的 /files/** 静态资源映射。
 * <p>授权规则：</p>
 * <ul>
 *   <li>/files/avatar/**                       公开（头像，低敏感）</li>
 *   <li>/files/audio/questions|answers/**      需登录且为该面试会话归属人</li>
 *   <li>/files/chat/**                         需登录且为该会话参与者（学生或企业）</li>
 *   <li>/files/&lt;简历文件名&gt;（根级文件）   需登录且为本人简历文件</li>
 * </ul>
 * 其余路径一律 404；同时做路径归一化与目录穿越校验。Token 支持 Authorization 头或 ?token= 查询参数
 * （后者供浏览器 &lt;img&gt;/&lt;a&gt; 场景使用，仍需通过上述归属校验）。
 */
@Controller
public class FileAccessController {

    private final Path uploadRoot;
    private final JwtUtil jwtUtil;
    private final ResumeMapper resumeMapper;
    private final InterviewSessionMapper sessionMapper;
    private final InterviewQuestionMapper questionMapper;
    private final InterviewAnswerMapper answerMapper;
    private final MarketChatMessageMapper chatMessageMapper;
    private final MarketConversationMapper conversationMapper;

    public FileAccessController(@Value("${app.upload.dir:./uploads}") String uploadDir,
                                JwtUtil jwtUtil,
                                ResumeMapper resumeMapper,
                                InterviewSessionMapper sessionMapper,
                                InterviewQuestionMapper questionMapper,
                                InterviewAnswerMapper answerMapper,
                                MarketChatMessageMapper chatMessageMapper,
                                MarketConversationMapper conversationMapper) {
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
        this.jwtUtil = jwtUtil;
        this.resumeMapper = resumeMapper;
        this.sessionMapper = sessionMapper;
        this.questionMapper = questionMapper;
        this.answerMapper = answerMapper;
        this.chatMessageMapper = chatMessageMapper;
        this.conversationMapper = conversationMapper;
    }

    @GetMapping("/files/**")
    public ResponseEntity<Resource> serve(HttpServletRequest request,
                                          @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth,
                                          @RequestParam(value = "token", required = false) String token) {
        String rel = relPath(request);
        if (rel == null) {
            return ResponseEntity.notFound().build();
        }
        Path file = resolveAllowed(rel);
        if (file == null) {
            return ResponseEntity.notFound().build();
        }
        Long userId = resolveUserId(auth, token);
        String[] segs = rel.split("/");
        WebResult decision = authorize(segs, "/files/" + rel, file, userId);
        if (decision == WebResult.FORBIDDEN) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        if (decision == WebResult.UNAUTHORIZED) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok()
                .headers(fileHeaders(file))
                .body(new FileSystemResource(file));
    }

    private enum WebResult {
        OK, UNAUTHORIZED, FORBIDDEN
    }

    private WebResult authorize(String[] segs, String url, Path file, Long userId) {
        switch (segs[0]) {
            case "avatar":
                return WebResult.OK;
            case "audio":
                if (segs.length < 3) {
                    return WebResult.FORBIDDEN;
                }
                if (userId == null) {
                    return WebResult.UNAUTHORIZED;
                }
                return allowAudio(segs[1], segs[2], userId) ? WebResult.OK : WebResult.FORBIDDEN;
            case "chat":
                if (userId == null) {
                    return WebResult.UNAUTHORIZED;
                }
                return allowChat(url, userId) ? WebResult.OK : WebResult.FORBIDDEN;
            default:
                if (segs.length != 1) {
                    return WebResult.FORBIDDEN;
                }
                if (userId == null) {
                    return WebResult.UNAUTHORIZED;
                }
                return allowResumeFile(file, userId) ? WebResult.OK : WebResult.FORBIDDEN;
        }
    }

    /** 从原始 URI 提取 /files/ 之后的相对路径并解码；拒绝空段、点段，杜绝穿越。 */
    private String relPath(HttpServletRequest request) {
        String raw = request.getRequestURI();
        String full;
        try {
            full = URLDecoder.decode(raw, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return null;
        }
        int idx = full.indexOf("/files/");
        if (idx < 0) {
            return null;
        }
        String rel = full.substring(idx + "/files/".length());
        if (rel.isEmpty()) {
            return null;
        }
        for (String s : rel.split("/")) {
            if (s.isEmpty() || s.equals(".") || s.equals("..")) {
                return null;
            }
        }
        return rel;
    }

    private Path resolveAllowed(String rel) {
        Path target = uploadRoot.resolve(rel).normalize();
        if (!target.startsWith(uploadRoot) || !Files.isRegularFile(target)) {
            return null;
        }
        return target;
    }

    private boolean allowAudio(String kind, String namePart, Long userId) {
        int dot = namePart.indexOf('.');
        String idStr = (dot >= 0 ? namePart.substring(0, dot) : namePart).replaceAll("[^0-9]", "");
        if (idStr.isEmpty()) {
            return false;
        }
        long id;
        try {
            id = Long.parseLong(idStr);
        } catch (NumberFormatException e) {
            return false;
        }
        if ("questions".equals(kind)) {
            InterviewQuestion q = questionMapper.selectById(id);
            return q != null && q.getSessionId() != null && ownsSession(q.getSessionId(), userId);
        }
        if ("answers".equals(kind)) {
            InterviewAnswer a = answerMapper.selectById(id);
            if (a == null || a.getQuestionId() == null) {
                return false;
            }
            InterviewQuestion q = questionMapper.selectById(a.getQuestionId());
            return q != null && q.getSessionId() != null && ownsSession(q.getSessionId(), userId);
        }
        return false;
    }

    private boolean ownsSession(Long sessionId, Long userId) {
        InterviewSession s = sessionMapper.selectById(sessionId);
        return s != null && userId.equals(s.getUserId());
    }

    private boolean allowChat(String url, Long userId) {
        MarketChatMessage msg = chatMessageMapper.selectOne(Wrappers.<MarketChatMessage>lambdaQuery()
                .eq(MarketChatMessage::getUrl, url));
        if (msg == null || msg.getConversationId() == null) {
            return false;
        }
        MarketConversation conv = conversationMapper.selectById(msg.getConversationId());
        return conv != null
                && (userId.equals(conv.getStudentId()) || userId.equals(conv.getCompanyId()));
    }

    private boolean allowResumeFile(Path file, Long userId) {
        Resume resume = resumeMapper.selectOne(Wrappers.<Resume>lambdaQuery()
                .eq(Resume::getFilePath, file.toString()));
        return resume != null && userId.equals(resume.getUserId());
    }

    private Long resolveUserId(String auth, String token) {
        String jwt = null;
        if (auth != null && auth.startsWith("Bearer ")) {
            jwt = auth.substring(7).trim();
        } else if (token != null && !token.isBlank()) {
            jwt = token.trim();
        }
        if (jwt == null || jwt.isEmpty()) {
            return null;
        }
        try {
            return jwtUtil.parseUserId(jwt);
        } catch (Exception e) {
            return null;
        }
    }

    private HttpHeaders fileHeaders(Path file) {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(mediaType(file.getFileName().toString()));
        h.set("X-Content-Type-Options", "nosniff");
        h.setContentDisposition(ContentDisposition.inline().filename(file.getFileName().toString()).build());
        return h;
    }

    private MediaType mediaType(String name) {
        int idx = name.lastIndexOf('.');
        String ext = idx < 0 ? "" : name.substring(idx + 1).toLowerCase(Locale.ROOT);
        return switch (ext) {
            case "jpg", "jpeg" -> MediaType.IMAGE_JPEG;
            case "png" -> MediaType.IMAGE_PNG;
            case "gif" -> MediaType.IMAGE_GIF;
            case "webp" -> MediaType.parseMediaType("image/webp");
            case "pdf" -> MediaType.APPLICATION_PDF;
            case "mp3" -> MediaType.parseMediaType("audio/mpeg");
            case "ogg" -> MediaType.parseMediaType("audio/ogg");
            case "wav" -> MediaType.parseMediaType("audio/wav");
            case "mp4" -> MediaType.parseMediaType("video/mp4");
            case "doc" -> MediaType.parseMediaType("application/msword");
            case "docx" -> MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
            case "xls" -> MediaType.parseMediaType("application/vnd.ms-excel");
            case "xlsx" -> MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            case "ppt" -> MediaType.parseMediaType("application/vnd.ms-powerpoint");
            case "pptx" -> MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.presentationml.presentation");
            case "txt" -> MediaType.parseMediaType("text/plain");
            default -> MediaType.APPLICATION_OCTET_STREAM;
        };
    }
}