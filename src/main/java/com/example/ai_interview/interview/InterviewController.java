package com.example.ai_interview.interview;

import com.example.ai_interview.common.Result;
import com.example.ai_interview.jd.JobJd;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 面试会话接口（文档 5.4 节）。M3 文字版：start → answer(text) → score → next → finish。
 */
@RestController
@RequestMapping("/api/interviews")
public class InterviewController {

    private final InterviewService interviewService;
    private final InterviewReportService reportService;

    public InterviewController(InterviewService interviewService, InterviewReportService reportService) {
        this.interviewService = interviewService;
        this.reportService = reportService;
    }

    /** 开始面试 → {sessionId, firstQuestion} */
    @PostMapping
    public Result<InterviewService.StartResult> start(@Valid @RequestBody StartInterviewRequest req) {
        return Result.ok(interviewService.start(req.getResumeId(), req.getJdId(), req.getMode()));
    }

    /** 基于「收藏/投递岗位」多选 JD 汇总后开始面试 → {sessionId, firstQuestion} */
    @PostMapping("/start-multi")
    public Result<InterviewService.StartResult> startMulti(@Valid @RequestBody StartMultiJobRequest req) {
        return Result.ok(interviewService.startFromMarketJobs(req.getResumeId(), req.getJobIds(), req.getMode()));
    }

    /** 仅汇总生成综合 JD（不开始面试）→ 新的 JobJd 记录，供「先生成、确认后再面试」两步流程使用 */
    @PostMapping("/prepare-jd")
    public Result<JobJd> prepareJd(@Valid @RequestBody AggregateJdRequest req) {
        return Result.ok(interviewService.prepareAggregateJd(req.getJobIds()));
    }

    /**
     * 作答。
     * <ul>
     *   <li>M3 文字版：传 text 字段</li>
     *   <li>M4 语音版：传 audio 录音文件，后端调侧车 ASR 转写落库</li>
     * </ul>
     * 两种模式都返回 {asrText, confidence, durationMs}。
     */
    @PostMapping("/{sid}/answer")
    public Result<InterviewService.AnswerResult> answer(@PathVariable Long sid,
                                                        @RequestParam(required = false) String text,
                                                        @RequestParam(required = false) MultipartFile audio) {
        if (audio != null && !audio.isEmpty()) {
            return Result.ok(interviewService.answerVoice(sid, audio));
        }
        if (text != null && !text.isBlank()) {
            return Result.ok(interviewService.answer(sid, text));
        }
        throw com.example.ai_interview.common.BizException.param("请通过 text 或 audio 提交作答内容");
    }

    /** 评分 → 该题五维评分（reasoner 3 次取中位数） */
    @PostMapping("/{sid}/score")
    public Result<ScoreResultVO> score(@PathVariable Long sid, @Valid @RequestBody ScoreRequest req) {
        return Result.ok(interviewService.score(sid, req.getQuestionId()));
    }

    /** 下一题（可能是追问）；finished=true 表示面试结束 */
    @PostMapping("/{sid}/next")
    public Result<NextQuestionVO> next(@PathVariable Long sid) {
        return Result.ok(interviewService.next(sid));
    }

    /** 生成总报告 */
    @PostMapping("/{sid}/finish")
    public Result<InterviewReportVO> finish(@PathVariable Long sid) {
        return Result.ok(reportService.build(interviewService.requireOwned(sid)));
    }

    /** 历史列表 */
    @GetMapping
    public Result<List<InterviewSession>> list() {
        return Result.ok(interviewService.listSessions());
    }

    /** 单场详情：题目 + 回答 + 分数 */
    @GetMapping("/{sid}")
    public Result<SessionDetailVO> detail(@PathVariable Long sid) {
        return Result.ok(interviewService.detail(sid));
    }
}