package com.example.ai_interview.resume;

import com.example.ai_interview.common.Result;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 简历接口（文档 5.2 节）。
 * POST /api/resumes/upload 上传解析；PUT /api/resumes/{id}/text 校正文本。
 */
@RestController
@RequestMapping("/api/resumes")
public class ResumeController {

    private final ResumeService resumeService;
    private final ExtractService extractService;

    public ResumeController(ResumeService resumeService, ExtractService extractService) {
        this.resumeService = resumeService;
        this.extractService = extractService;
    }

    /** A1：上传简历，5 秒内返回解析文本，双栏给 parseWarning */
    @PostMapping("/upload")
    public Result<ResumeService.UploadResult> upload(@RequestParam("file") MultipartFile file) {
        return Result.ok(resumeService.upload(file));
    }

    /** 我的简历列表 */
    @GetMapping
    public Result<java.util.List<Resume>> list() {
        return Result.ok(resumeService.listMine());
    }

    /** 删除我的简历 */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        resumeService.deleteMine(id);
        return Result.ok();
    }

    /** 保存人工校正文本，corrected=1 */
    @PutMapping("/{id}/text")
    public Result<Void> updateText(@PathVariable Long id, @Valid @RequestBody UpdateTextRequest req) {
        resumeService.updateText(id, req.getRawText());
        return Result.ok();
    }

    /** 事件结构化抽取（LLM-1），同步 3-8 秒 */
    @PostMapping("/{id}/extract")
    public Result<ExtractService.ExtractResult> extract(@PathVariable Long id) {
        return Result.ok(extractService.extract(id));
    }
}