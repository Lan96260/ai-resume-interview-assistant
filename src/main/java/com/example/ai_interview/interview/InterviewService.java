package com.example.ai_interview.interview;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ai_interview.ai.JdMergeResult;
import com.example.ai_interview.ai.JsonGuard;
import com.example.ai_interview.ai.PromptLoader;
import com.example.ai_interview.ai.VoiceClient;
import com.example.ai_interview.common.BizException;
import com.example.ai_interview.common.UserContext;
import com.example.ai_interview.jd.CapabilityGap;
import com.example.ai_interview.jd.JdCreateRequest;
import com.example.ai_interview.jd.JdService;
import com.example.ai_interview.jd.JobJd;
import com.example.ai_interview.market.MarketJob;
import com.example.ai_interview.market.MarketService;
import com.example.ai_interview.resume.ExtractService;
import com.example.ai_interview.resume.Resume;
import com.example.ai_interview.resume.ResumeEvent;
import com.example.ai_interview.resume.ResumeEventMapper;
import com.example.ai_interview.resume.ResumeService;
import com.example.ai_interview.voice.AudioStorageService;
import com.example.ai_interview.voice.HotwordService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 面试会话编排（LLM-3 出题 / LLM-5 追问，文档 5.4 / 7.4 / 7.6 节）。
 * <p>缺口驱动：从 capability_gap 按权重降序取未考察缺口 → ask_v1 出题；
 * 评分后若某维 < 3 且未达两层，followup_v1 追问。
 * voice 模式：每道题生成后 TTS 合成题目音频（audioUrl 供前端逐句播放）；作答录音走 ASR 转写落库。</p>
 */
@Service
public class InterviewService {

    private static final Logger log = LoggerFactory.getLogger(InterviewService.class);

    /** 追问触发阈值（A9 验收：某维低于 3 分） */
    private static final double WEAK_DIMENSION_THRESHOLD = 3.0;
    /** 追问最多两层：主问题 depth=0，追问 depth=1/2 */
    private static final int MAX_DEPTH = 2;

    private final InterviewSessionMapper sessionMapper;
    private final InterviewQuestionMapper questionMapper;
    private final InterviewAnswerMapper answerMapper;
    private final ResumeService resumeService;
    private final JdService jdService;
    private final ExtractService extractService;
    private final ResumeEventMapper resumeEventMapper;
    private final JsonGuard jsonGuard;
    private final PromptLoader promptLoader;
    private final ScoreService scoreService;
    private final VoiceClient voiceClient;
    private final AudioStorageService audioStorageService;
    private final HotwordService hotwordService;
    private final MarketService marketService;

    public InterviewService(InterviewSessionMapper sessionMapper,
                            InterviewQuestionMapper questionMapper,
                            InterviewAnswerMapper answerMapper,
                            ResumeService resumeService,
                            JdService jdService,
                            ExtractService extractService,
                            ResumeEventMapper resumeEventMapper,
                            JsonGuard jsonGuard,
                            PromptLoader promptLoader,
                            ScoreService scoreService,
                            VoiceClient voiceClient,
                            AudioStorageService audioStorageService,
                            HotwordService hotwordService,
                            MarketService marketService) {
        this.sessionMapper = sessionMapper;
        this.questionMapper = questionMapper;
        this.answerMapper = answerMapper;
        this.resumeService = resumeService;
        this.jdService = jdService;
        this.extractService = extractService;
        this.resumeEventMapper = resumeEventMapper;
        this.jsonGuard = jsonGuard;
        this.promptLoader = promptLoader;
        this.scoreService = scoreService;
        this.voiceClient = voiceClient;
        this.audioStorageService = audioStorageService;
        this.hotwordService = hotwordService;
        this.marketService = marketService;
    }

    /** 校验场次归属并返回。 */
    public InterviewSession requireOwned(Long sid) {
        InterviewSession s = sessionMapper.selectById(sid);
        if (s == null) {
            throw BizException.param("面试场次不存在");
        }
        if (!s.getUserId().equals(UserContext.getUserId())) {
            throw BizException.forbidden("无权访问该场次");
        }
        return s;
    }

    /**
     * 开始面试：查询缺口 → 生成 ASR 热词表（语音模式）→ 出首题 → TTS 合成首题音频 → 返回 sessionId 与首题。
     *
     * @param mode voice（默认，生成热词表 + TTS）| text（纯文字，M3 兼容）
     */
    @Transactional
    public StartResult start(Long resumeId, Long jdId, String mode) {
        Resume resume = resumeService.requireOwned(resumeId);
        JobJd jd = jdService.requireOwned(jdId);
        // 简历若尚未经历结构化抽取（LLM-1），自动补齐，保证任意简历可直接开始面试
        ensureResumeEvents(resume.getId());
        List<CapabilityGap> gaps = jdService.listGaps(resumeId, jdId);
        if (gaps.isEmpty() || gaps.stream().noneMatch(g -> "gap".equals(g.getStatus()))) {
            // 未匹配过或全部 covered：先执行匹配沉淀缺口
            jdService.match(resumeId, jdId);
            gaps = jdService.listGaps(resumeId, jdId);
        }
        List<CapabilityGap> gapTargets = gaps.stream()
                .filter(g -> "gap".equals(g.getStatus()))
                .toList();
        if (gapTargets.isEmpty()) {
            throw BizException.param("该 JD 无能力缺口，无需面试");
        }

        boolean voice = !"text".equalsIgnoreCase(mode == null ? "" : mode);
        InterviewSession session = new InterviewSession();
        session.setUserId(UserContext.getUserId());
        session.setResumeId(resumeId);
        session.setJdId(jdId);
        session.setMode(voice ? "voice" : "text");
        session.setStatus("ongoing");
        session.setStartedAt(LocalDateTime.now());
        if (voice) {
            // 文档 5.4.1：热词表从简历技术栈 + JD 能力提取，逗号分隔注入 ASR
            List<ResumeEvent> events = resumeEventMapper.selectList(
                    Wrappers.<ResumeEvent>lambdaQuery()
                            .eq(ResumeEvent::getResumeId, resume.getId())
                            .orderByAsc(ResumeEvent::getSeq));
            String hotwords = hotwordService.buildHotwords(events, gaps);
            session.setHotwordsJson(hotwords);
        }
        sessionMapper.insert(session);

        List<String> alreadyAsked = alreadyAskedGaps(session.getId());
        InterviewQuestionVO first = askMainQuestion(session.getId(), jd.getTitle(), resume, gapTargets, alreadyAsked,
                voice);
        log.info("interview started: session={} resume={} jd={} mode={} firstQ={}",
                session.getId(), resumeId, jdId, session.getMode(), first.getId());
        return new StartResult(session.getId(), first);
    }

    /** 简历无经历事件时自动触发经历结构化抽取（LLM-1），抽取失败抛出明确异常。 */
    private void ensureResumeEvents(Long resumeId) {
        Long count = resumeEventMapper.selectCount(Wrappers.<ResumeEvent>lambdaQuery()
                .eq(ResumeEvent::getResumeId, resumeId));
        if (count != null && count > 0) {
            return;
        }
        log.info("resume {} has no events, auto extract before interview", resumeId);
        extractService.extract(resumeId);
    }

    /**
     * 从「我的收藏 + 投递记录」多选岗位 JD 汇总生成一份综合 JD（新建 JD 记录），不启动面试。
     * 供前端「先生成汇总 JD、确认后再开始面试」的两步流程使用。
     */
    @Transactional
    public JobJd prepareAggregateJd(List<Long> jobIds) {
        List<MarketJob> jobs = marketService.verifyAndCollectMyJobs(jobIds);
        String merged = mergeJds(jobs);
        if (merged == null || merged.isBlank()) {
            throw BizException.model("岗位 JD 汇总失败，请稍后重试");
        }
        JdCreateRequest jdReq = new JdCreateRequest();
        jdReq.setTitle("多岗位汇总 JD（" + jobs.size() + " 个岗位）");
        jdReq.setCompany("多岗位汇总");
        jdReq.setContent(merged);
        JobJd mergedJd = jdService.create(jdReq);
        log.info("prepare aggregate jd done: jd={} jobs={}", mergedJd.getId(), jobs.size());
        return mergedJd;
    }

    /**
     * 从「我的收藏 + 投递记录」多选岗位 JD 汇总后开始面试：
     * DeepSeek 对多岗位 JD 做统一汇总，生成一份综合 JD（新建 JD 记录），再走标准面试流程。
     * 汇总期间 ai_call_log 以 scene=jdmerge 埋点；与阿里云百炼出货/评分链路相互独立、互不冲突。
     */
    @Transactional
    public StartResult startFromMarketJobs(Long resumeId, List<Long> jobIds, String mode) {
        resumeService.requireOwned(resumeId);
        JobJd mergedJd = prepareAggregateJd(jobIds);
        return start(resumeId, mergedJd.getId(), mode);
    }

    /** DeepSeek 汇总：按岗位逐个列出标题/类型/薪资/城市/描述/要求，输出统一的综合 JD。 */
    private String mergeJds(List<MarketJob> jobs) {
        StringBuilder sources = new StringBuilder();
        for (int i = 0; i < jobs.size(); i++) {
            MarketJob j = jobs.get(i);
            sources.append((i + 1) + ". 【" + safe(j.getTitle()) + "】"
                    + safe(j.getCompanyName()) + " · " + safe(j.getCity()) + " · "
                    + safe(j.getWorkType()) + " · " + safe(j.getSalaryText()))
                    .append("\n岗位描述：").append(safe(j.getDescription()))
                    .append("\n任职要求：").append(safe(j.getRequirements()))
                    .append("\n\n");
        }
        String prompt = "你是资深面试官，需要把以下 " + jobs.size() + " 个岗位 JD 汇总成一份结构化的综合岗位 JD，"
                + "用于模拟面试出题。综合 JD 要覆盖共同核心职责、技能要求与软性要求，"
                + "不同岗位的差异化要求也要保留。只输出 JSON：{\"content\":\"汇总后的完整 JD 文本\"}\n\n"
                + sources;
        JdMergeResult result = jsonGuard.callJson(prompt, JdMergeResult.class, 0.3, 1500, null, "jdmerge");
        if (result == null) {
            return null;
        }
        return result.getContent();
    }

    private String safe(String s) {
        return s == null ? "" : s;
    }

    private List<String> alreadyAskedGaps(Long sessionId) {
        return questionMapper.selectList(Wrappers.<InterviewQuestion>lambdaQuery()
                        .eq(InterviewQuestion::getSessionId, sessionId)
                        .eq(InterviewQuestion::getDepth, 0))
                .stream().map(InterviewQuestion::getTargetGap)
                .filter(Objects::nonNull)
                .toList();
    }

    /** 出主问题：按缺口权重降序，取未考察的一个缺口。voice 模式下 TTS 合成题目音频。 */
    InterviewQuestionVO askMainQuestion(Long sessionId, String jdTitle, Resume resume,
                                        List<CapabilityGap> gapTargets, List<String> asked,
                                        boolean voice) {
        CapabilityGap target = gapTargets.stream()
                .filter(g -> !asked.contains(g.getCapability()))
                .max(java.util.Comparator.comparing(CapabilityGap::getWeight))
                .orElse(null);
        if (target == null) {
            throw BizException.param("没有可出的主问题了");
        }
        List<ResumeEvent> events = resumeEventMapper.selectList(
                Wrappers.<ResumeEvent>lambdaQuery()
                        .eq(ResumeEvent::getResumeId, resume.getId())
                        .orderByAsc(ResumeEvent::getSeq));
        String gapsJson = "[" + jsonQuote(target.getCapability()) + "]";
        String prompt = promptLoader.render("ask_v1", Map.of(
                "job_title", jdTitle == null ? "" : jdTitle,
                "gaps_json", gapsJson,
                "events_brief", eventsBrief(events)));
        // 文档 10.2：出题用 deepseek-chat temperature=0.3, max_tokens=200
        LlmAskResult llm = jsonGuard.callJson(prompt, LlmAskResult.class, 0.3, 200, null, "ask");
        if (llm == null || llm.getQuestion() == null) {
            throw BizException.model("出题失败，模型未返回有效结果，请重试");
        }
        int nextSeq = nextSeq(sessionId);
        InterviewQuestion q = new InterviewQuestion();
        q.setSessionId(sessionId);
        q.setSeq(nextSeq);
        q.setDimension(safeDimension(llm.getDimension()));
        q.setTargetGap(target.getCapability());
        q.setContent(llm.getQuestion());
        q.setParentId(null);
        q.setDepth(0);
        q.setAskedAt(LocalDateTime.now());
        questionMapper.insert(q);
        if (voice) {
            synthesizeQuestionAudio(q);
        }
        return new InterviewQuestionVO(q);
    }

    /** 追问：针对弱维度出追问（depth+1，最多两层）。 */
    InterviewQuestionVO askFollowup(Long sessionId, InterviewQuestion parent,
                                    String weakDimension, double weakScore, String reason,
                                    boolean voice) {
        InterviewAnswer answer = latestAnswer(parent.getId());
        String prompt = promptLoader.render("followup_v1", Map.of(
                "weak_dimension", weakDimension,
                "score", String.valueOf((int) Math.round(weakScore)),
                "question", nvl(parent.getContent()),
                "answer", nvl(answer == null ? "" : answer.getAsrText()),
                "reason", nvl(reason)));
        // 文档 10.2：追问用 temperature=0.3, max_tokens=120
        LlmFollowupResult llm = jsonGuard.callJson(prompt, LlmFollowupResult.class, 0.3, 120, null, "followup");
        if (llm == null || llm.getQuestion() == null) {
            throw BizException.model("追问生成失败，模型未返回有效结果，请重试");
        }
        int nextSeq = nextSeq(sessionId);
        int depth = parent.getDepth() == null ? 0 : parent.getDepth();
        InterviewQuestion q = new InterviewQuestion();
        q.setSessionId(sessionId);
        q.setSeq(nextSeq);
        q.setDimension(weakDimension);
        q.setTargetGap(parent.getTargetGap());
        q.setContent(llm.getQuestion());
        q.setParentId(parent.getId());
        q.setDepth(Math.min(depth + 1, MAX_DEPTH));
        q.setAskedAt(LocalDateTime.now());
        questionMapper.insert(q);
        if (voice) {
            synthesizeQuestionAudio(q);
        }
        return new InterviewQuestionVO(q);
    }

    /** TTS 合成题目音频并回写 audioUrl；失败时降级（不阻塞整个问答链路）。 */
    private void synthesizeQuestionAudio(InterviewQuestion q) {
        try {
            byte[] audio = voiceClient.synthesize(q.getContent(), null, null);
            String ext = VoiceClient.guessExtension(audio);
            String url = audioStorageService.saveQuestionAudio(q.getId(), audio, ext);
            q.setAudioUrl(url);
            questionMapper.updateById(q);
            log.info("question tts done: q={} url={}", q.getId(), url);
        } catch (Exception e) {
            log.warn("question tts failed, skip audio: q={} err={}", q.getId(), e.getMessage());
        }
    }

    /**
     * 回答：文字版直接落 asr_text，返回简化 ASR 结构。
     */
    @Transactional
    public AnswerResult answer(Long sid, String text) {
        InterviewSession session = requireOwned(sid);
        if (!"ongoing".equals(session.getStatus())) {
            throw BizException.param("该场面试已结束");
        }
        if (text == null || text.isBlank()) {
            throw BizException.param("回答内容不能为空");
        }
        Long questionId = latestUnansweredQuestionId(sid);
        if (questionId == null) {
            throw BizException.param("当前没有待回答的题目");
        }
        InterviewAnswer a = new InterviewAnswer();
        a.setQuestionId(questionId);
        a.setAsrText(text.trim());
        a.setAsrConfidence(new BigDecimal("1.000"));
        a.setDurationMs(0);
        a.setInterrupted(0);
        answerMapper.insert(a);

        int chars = text.trim().length();
        int words = Math.max(1, text.trim().split("[\\s,，。.!！?？;；]+").length);
        double durationMin = Math.max(1, chars / 3.0) / 60.0;
        int speechRate = (int) Math.round(words / durationMin);
        a.setSpeechRate(speechRate);
        a.setFillerCount(countFillers(text));
        a.setResponseLatencyMs(0);
        answerMapper.updateById(a);

        return new AnswerResult(text.trim(), 1.0, a.getDurationMs());
    }

    /**
     * 语音作答（M4）：保存录音 → 调用语音侧车 ASR 转写（注入本场热词表）→ 语音指标落库。
     */
    @Transactional
    public AnswerResult answerVoice(Long sid, MultipartFile audio) {
        InterviewSession session = requireOwned(sid);
        if (!"ongoing".equals(session.getStatus())) {
            throw BizException.param("该场面试已结束");
        }
        if (audio == null || audio.isEmpty()) {
            throw BizException.param("录音文件不能为空");
        }
        Long questionId = latestUnansweredQuestionId(sid);
        if (questionId == null) {
            throw BizException.param("当前没有待回答的题目");
        }
        long latency = System.currentTimeMillis();

        String audioUrl = audioStorageService.saveAnswerAudio(questionId, audio);
        byte[] bytes;
        try {
            bytes = audio.getBytes();
        } catch (Exception e) {
            throw BizException.param("读取录音文件失败");
        }
        String hotwords = session.getHotwordsJson();
        VoiceClient.AsrResult asr;
        try {
            asr = voiceClient.recognize(bytes,
                    audioStorageService.extOf(audio.getOriginalFilename()), hotwords);
        } catch (com.example.ai_interview.common.BizException e) {
            throw e;
        } catch (Exception e) {
            throw BizException.model("语音识别失败: " + e.getMessage());
        }
        String asrText = asr.text() == null ? "" : asr.text().trim();
        if (asrText.isEmpty()) {
            throw BizException.param("未识别到有效语音内容，请重新作答");
        }

        InterviewAnswer a = new InterviewAnswer();
        a.setQuestionId(questionId);
        a.setAudioUrl(audioUrl);
        a.setAsrText(asrText);
        a.setAsrConfidence(BigDecimal.valueOf(asr.confidence()));
        a.setDurationMs(asr.durationMs());
        a.setInterrupted(0);
        a.setResponseLatencyMs((int) (System.currentTimeMillis() - latency));
        answerMapper.insert(a);

        int chars = asrText.length();
        int words = Math.max(1, asrText.split("[\\s,，。.!！?？;；]+").length);
        double durationMin = Math.max(1, chars / 3.0) / 60.0;
        int speechRate = (int) Math.round(words / durationMin);
        a.setSpeechRate(speechRate);
        a.setFillerCount(countFillers(asrText));
        answerMapper.updateById(a);

        log.info("voice answer done: q={} chars={} confidence={}", questionId, chars, asr.confidence());
        return new AnswerResult(asrText, asr.confidence(), asr.durationMs());
    }

    /**
     * 评分：调用 ScoreService（reasoner 3 次取中位数）。
     * 注意：不开启声明式事务——reasoner 单次调用秒级，事务期间会独占连接池连接（上限 10），并发评分易耗尽连接池。
     * ScoreService 内部同样无事务，落库为单条自提交更新。
     */
    public ScoreResultVO score(Long sid, Long questionId) {
        requireOwned(sid);
        InterviewQuestion q = questionMapper.selectById(questionId);
        if (q == null || !q.getSessionId().equals(sid)) {
            throw BizException.param("题目不存在或不属于该场次");
        }
        InterviewAnswer answer = latestAnswer(questionId);
        if (answer == null) {
            throw BizException.param("该题目尚未作答");
        }
        return scoreService.score(q, answer);
    }

    /**
     * 下一题：弱维且未达两层 → 追问；否则出新主问题；无缺口可考 → finished。
     * voice 模式下新的题目在 askMain/askFollowup 中自动 TTS 合成音频。
     */
    public NextQuestionVO next(Long sid) {
        requireOwned(sid);
        // 找到已评分的最新主链题目
        List<InterviewQuestion> all = questionsOf(sid);
        InterviewQuestion lastScored = null;
        for (InterviewQuestion q : all) {
            InterviewAnswer a = latestAnswer(q.getId());
            if (a != null && a.getScoreJson() != null) {
                lastScored = q;
            }
        }
        InterviewSession session = requireOwned(sid);
        boolean voice = "voice".equals(session.getMode());
        if (lastScored != null) {
            ScoreResultVO last = scoreService.parseStored(lastScored, latestAnswer(lastScored.getId()));
            if (last != null) {
                Map.Entry<String, ScoreResultVO.DimensionScore> weakest = weakestDimension(last);
                int depth = lastScored.getDepth() == null ? 0 : lastScored.getDepth();
                if (weakest != null && weakest.getValue().score() < WEAK_DIMENSION_THRESHOLD && depth < MAX_DEPTH) {
                    String reason = last.getScores() == null ? ""
                            : nvl(last.getScores().containsKey(weakest.getKey())
                                    ? last.getScores().get(weakest.getKey()).reason() : "");
                    InterviewQuestionVO followup = askFollowup(sid, lastScored,
                            weakest.getKey(), weakest.getValue().score(), reason, voice);
                    return new NextQuestionVO(followup, false, "追问");
                }
            }
        }
        // 主问题
        Resume resume = resumeService.requireOwned(session.getResumeId());
        JobJd jd = jdService.requireOwned(session.getJdId());
        List<CapabilityGap> gaps = jdService.listGaps(resume.getId(), session.getJdId());
        List<CapabilityGap> gapTargets = gaps.stream().filter(g -> "gap".equals(g.getStatus())).toList();
        List<String> asked = alreadyAskedGaps(sid);
        CapabilityGap next = gapTargets.stream()
                .filter(g -> !asked.contains(g.getCapability()))
                .max(java.util.Comparator.comparing(CapabilityGap::getWeight))
                .orElse(null);
        if (next == null) {
            return new NextQuestionVO(null, true, "全部缺口已考察，面试结束");
        }
        InterviewQuestionVO main = askMainQuestion(sid, jd.getTitle(), resume, gapTargets, asked, voice);
        return new NextQuestionVO(main, false, "新问题");
    }

    /** 全部已答问题。 */
    public List<InterviewQuestion> questionsOf(Long sid) {
        return questionMapper.selectList(Wrappers.<InterviewQuestion>lambdaQuery()
                .eq(InterviewQuestion::getSessionId, sid)
                .orderByAsc(InterviewQuestion::getSeq));
    }

    /** 单场详情（题目 + 回答 + 分数）。 */
    public SessionDetailVO detail(Long sid) {
        InterviewSession session = requireOwned(sid);
        List<InterviewQuestion> questions = questionsOf(sid);
        List<SessionDetailVO.Item> items = new ArrayList<>();
        for (InterviewQuestion q : questions) {
            items.add(new SessionDetailVO.Item(new InterviewQuestionVO(q), latestAnswer(q.getId())));
        }
        return new SessionDetailVO(session, items);
    }

    /** 场次历史列表。 */
    public List<InterviewSession> listSessions() {
        return sessionMapper.selectList(Wrappers.<InterviewSession>lambdaQuery()
                .eq(InterviewSession::getUserId, UserContext.getUserId())
                .orderByDesc(InterviewSession::getId));
    }

    InterviewAnswer latestAnswer(Long questionId) {
        return answerMapper.selectOne(Wrappers.<InterviewAnswer>lambdaQuery()
                .eq(InterviewAnswer::getQuestionId, questionId)
                .orderByDesc(InterviewAnswer::getId)
                .last("limit 1"));
    }

    private Long latestUnansweredQuestionId(Long sid) {
        List<InterviewQuestion> all = questionsOf(sid);
        for (int i = all.size() - 1; i >= 0; i--) {
            if (latestAnswer(all.get(i).getId()) == null) {
                return all.get(i).getId();
            }
        }
        return null;
    }

    private int nextSeq(Long sessionId) {
        Integer max = questionMapper.selectList(Wrappers.<InterviewQuestion>lambdaQuery()
                        .eq(InterviewQuestion::getSessionId, sessionId))
                .stream().map(InterviewQuestion::getSeq)
                .filter(Objects::nonNull).max(Integer::compareTo)
                .orElse(0);
        return max + 1;
    }

    private Map.Entry<String, ScoreResultVO.DimensionScore> weakestDimension(ScoreResultVO vo) {
        if (vo.getScores() == null || vo.getScores().isEmpty()) {
            return null;
        }
        return vo.getScores().entrySet().stream()
                .min(java.util.Comparator.comparingDouble(e -> e.getValue().score()))
                .orElse(null);
    }

    private String safeDimension(String s) {
        if (s == null) {
            return "relevance";
        }
        String v = s.trim().toLowerCase();
        if (java.util.Set.of("relevance", "structure", "evidence", "clarity", "reflection").contains(v)) {
            return v;
        }
        return "relevance";
    }

    private String eventsBrief(List<ResumeEvent> events) {
        List<String> brief = new ArrayList<>();
        for (ResumeEvent e : events) {
            brief.add(seq(e.getTitle()) + nvl(e.getStarSituation()) + nvl(e.getStarTask())
                    + nvl(e.getStarAction()) + nvl(e.getStarResult()));
        }
        return String.join("；", brief).substring(0, Math.min(600, String.join("；", brief).length()));
    }

    private String seq(String s) {
        return s + "：";
    }

    private String jsonQuote(String s) {
        return "{\"capability\":\"" + escape(s == null ? "" : s) + "\",\"weight\":0}";
    }

    private String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private int countFillers(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        String[] fillers = {"嗯", "呃", "那个", "然后那个", "就是说", "emm", "um"};
        int count = 0;
        for (String f : fillers) {
            int idx = text.indexOf(f);
            while (idx >= 0) {
                count++;
                idx = text.indexOf(f, idx + f.length());
            }
        }
        return count;
    }

    private String nvl(String s) {
        return s == null ? "" : s;
    }

    public record StartResult(Long sessionId, InterviewQuestionVO firstQuestion) {
    }

    public record AnswerResult(String asrText, double confidence, int durationMs) {
    }
}