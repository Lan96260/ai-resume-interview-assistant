package com.example.ai_interview.matchhistory;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ai_interview.common.BizException;
import com.example.ai_interview.common.UserContext;
import com.example.ai_interview.jd.JdService;
import com.example.ai_interview.jd.MatchResultVO;
import com.example.ai_interview.market.MarketJob;
import com.example.ai_interview.market.MarketService;
import com.example.ai_interview.resume.ExtractService;
import com.example.ai_interview.resume.ResumeEvent;
import com.example.ai_interview.resume.ResumeEventMapper;
import com.example.ai_interview.resume.ResumeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

/**
 * 简历 × 岗位 JD 匹配度分析（求职端「模拟面试」下的分析入口）。
 * 复用 JdService.matchText 的 match_v1 链路对上报简历与收藏/投递岗位做匹配，
 * 结果快照落 match_history，支持历史记录回看。无能力项时自动触发经历抽取（LLM-1）。
 */
@Service
public class MatchHistoryService {

    private static final Logger log = LoggerFactory.getLogger(MatchHistoryService.class);

    private final MatchHistoryMapper matchHistoryMapper;
    private final ResumeService resumeService;
    private final ResumeEventMapper resumeEventMapper;
    private final ExtractService extractService;
    private final MarketService marketService;
    private final JdService jdService;
    private final ObjectMapper objectMapper;

    public MatchHistoryService(MatchHistoryMapper matchHistoryMapper,
                               ResumeService resumeService,
                               ResumeEventMapper resumeEventMapper,
                               ExtractService extractService,
                               MarketService marketService,
                               JdService jdService,
                               ObjectMapper objectMapper) {
        this.matchHistoryMapper = matchHistoryMapper;
        this.resumeService = resumeService;
        this.resumeEventMapper = resumeEventMapper;
        this.extractService = extractService;
        this.marketService = marketService;
        this.jdService = jdService;
        this.objectMapper = objectMapper;
    }

    /**
     * 执行匹配度分析：校验简历归属与岗位归属(收藏/投递) → 确保经历事件 → LLM 匹配 → 落历史。
     */
    @Transactional
    public MatchAnalysisVO analyze(Long resumeId, Long jobId) {
        Long uid = UserContext.getUserId();
        resumeService.requireOwned(resumeId);
        List<MarketJob> jobs = marketService.verifyAndCollectMyJobs(List.of(jobId));
        MarketJob job = jobs.get(0);

        ensureResumeEvents(resumeId);
        String jdText = buildJdText(job);
        MatchResultVO result = jdService.matchText(resumeId, job.getCompanyName(), jdText);

        MatchHistory history = new MatchHistory();
        history.setUserId(uid);
        history.setResumeId(resumeId);
        history.setJobId(job.getId());
        history.setJobTitle(safe(job.getTitle()).isBlank() ? "未命名岗位" : job.getTitle());
        history.setCompanyName(job.getCompanyName());
        history.setScore(result.getScore());
        try {
            history.setResultJson(objectMapper.writeValueAsString(result));
        } catch (Exception e) {
            log.warn("match result serialize failed, saved without snapshot: {}", e.getMessage());
        }
        matchHistoryMapper.insert(history);

        log.info("match analysis saved: userId={} resume={} job={} score={}",
                uid, resumeId, job.getId(), result.getScore());
        return toVO(history, result);
    }

    /** 我的历史分析记录（最近优先，最多 30 条）。 */
    public List<MatchAnalysisVO> listHistory() {
        Long uid = UserContext.getUserId();
        List<MatchHistory> rows = matchHistoryMapper.selectList(Wrappers.<MatchHistory>lambdaQuery()
                .eq(MatchHistory::getUserId, uid)
                .orderByDesc(MatchHistory::getId)
                .last("LIMIT 30"));
        List<MatchAnalysisVO> vos = new ArrayList<>();
        for (MatchHistory h : rows) {
            vos.add(toVO(h, parseResult(h.getResultJson())));
        }
        return vos;
    }

    /** 简历无经历事件时自动触发经历结构化抽取（LLM-1），抽取失败抛出明确异常。 */
    private void ensureResumeEvents(Long resumeId) {
        Long count = resumeEventMapper.selectCount(Wrappers.<ResumeEvent>lambdaQuery()
                .eq(ResumeEvent::getResumeId, resumeId));
        if (count != null && count > 0) {
            return;
        }
        log.info("resume {} has no events, auto extract before match analysis", resumeId);
        extractService.extract(resumeId);
    }

    /** 复用模拟面试的岗位 JD 文本拼装格式，作为 match_v1 的 jd_text。 */
    private String buildJdText(MarketJob j) {
        return "【" + safe(j.getTitle()) + "】" + safe(j.getCompanyName())
                + " · " + safe(j.getCity()) + " · " + safe(j.getWorkType())
                + " · " + safe(j.getSalaryText())
                + "\n岗位描述：" + safe(j.getDescription())
                + "\n任职要求：" + safe(j.getRequirements());
    }

    private MatchAnalysisVO toVO(MatchHistory h, MatchResultVO result) {
        MatchAnalysisVO vo = new MatchAnalysisVO();
        vo.setId(h.getId());
        vo.setResumeId(h.getResumeId());
        vo.setJobId(h.getJobId());
        vo.setJobTitle(h.getJobTitle());
        vo.setCompanyName(h.getCompanyName());
        vo.setScore(h.getScore());
        vo.setCreatedAt(h.getCreatedAt());
        vo.setResult(result);
        return vo;
    }

    private MatchResultVO parseResult(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, MatchResultVO.class);
        } catch (Exception e) {
            log.warn("match history result json corrupt: {}", e.getMessage());
            return null;
        }
    }

    private String safe(String s) {
        return s == null ? "" : s;
    }
}