package com.example.ai_interview.jd;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ai_interview.ai.JsonGuard;
import com.example.ai_interview.ai.PromptLoader;
import com.example.ai_interview.common.BizException;
import com.example.ai_interview.common.UserContext;
import com.example.ai_interview.forum.CompanyCommunityService;
import com.example.ai_interview.resume.Resume;
import com.example.ai_interview.resume.ResumeEvent;
import com.example.ai_interview.resume.ResumeEventMapper;
import com.example.ai_interview.resume.ResumeService;
import io.micrometer.common.util.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * JD 管理与能力匹配（LLM match_v1，文档 5.3 / 7.3 节）。
 * <p>匹配链路：简历事件流 → match_v1 输出能力项 → 加权覆盖分 → 落 capability_gap。
 * 同一简历+JD 匹配结果 Redis 缓存 24h（文档 10.3 节）。</p>
 */
@Service
public class JdService {

    private static final Logger log = LoggerFactory.getLogger(JdService.class);

    private final JobJdMapper jobJdMapper;
    private final CapabilityGapMapper gapMapper;
    private final ResumeService resumeService;
    private final ResumeEventMapper resumeEventMapper;
    private final JsonGuard jsonGuard;
    private final PromptLoader promptLoader;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final CompanyCommunityService companyCommunityService;

    public JdService(JobJdMapper jobJdMapper, CapabilityGapMapper gapMapper,
                     ResumeService resumeService, ResumeEventMapper resumeEventMapper,
                     JsonGuard jsonGuard, PromptLoader promptLoader,
                     StringRedisTemplate redisTemplate, ObjectMapper objectMapper,
                     CompanyCommunityService companyCommunityService) {
        this.jobJdMapper = jobJdMapper;
        this.gapMapper = gapMapper;
        this.resumeService = resumeService;
        this.resumeEventMapper = resumeEventMapper;
        this.jsonGuard = jsonGuard;
        this.promptLoader = promptLoader;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.companyCommunityService = companyCommunityService;
    }

    /** JD 录入：归一化公司名落库，返回 id。 */
    public JobJd create(JdCreateRequest req) {
        JobJd jd = new JobJd();
        jd.setUserId(UserContext.getUserId());
        jd.setTitle(req.getTitle());
        jd.setCompany(CompanyNormalizer.normalize(req.getCompany()));
        jd.setContent(req.getContent());
        jobJdMapper.insert(jd);
        log.info("jd created: id={} company={}", jd.getId(), jd.getCompany());
        return jd;
    }

    /** 校验 JD 归属并返回。 */
    public JobJd requireOwned(Long id) {
        JobJd jd = jobJdMapper.selectById(id);
        if (jd == null) {
            throw BizException.param("JD 不存在");
        }
        if (!jd.getUserId().equals(UserContext.getUserId())) {
            throw BizException.forbidden("无权访问该 JD");
        }
        return jd;
    }

    /** JD 列表（我的）。 */
    public List<JobJd> listMine() {
        return jobJdMapper.selectList(Wrappers.<JobJd>lambdaQuery()
                .eq(JobJd::getUserId, UserContext.getUserId())
                .orderByDesc(JobJd::getId));
    }

    /** 重命名 JD（自定义标题）。 */
    public JobJd rename(Long id, String title) {
        JobJd jd = requireOwned(id);
        jd.setTitle((title == null || title.isBlank()) ? "未命名 JD" : title.trim());
        jobJdMapper.updateById(jd);
        log.info("jd renamed: id={} title={}", id, jd.getTitle());
        return jd;
    }

    /** 删除 JD：同时清理其能力缺口与匹配缓存，防止残留。 */
    public void delete(Long id) {
        requireOwned(id);
        jobJdMapper.deleteById(id);
        // 删除该 JD 的能力缺口
        gapMapper.delete(Wrappers.<CapabilityGap>lambdaQuery()
                .eq(CapabilityGap::getJdId, id));
        // 清理该 JD 的匹配缓存（match:resumeId:jdId:hash）
        try {
            var keys = redisTemplate.keys("match:*:" + id + ":*");
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
        } catch (Exception e) {
            log.warn("jd delete cache evict failed: {}", e.getMessage());
        }
        log.info("jd deleted: id={}", id);
    }

    /**
     * 能力匹配：LLM-3 之前的前置，输出综合分 + covered/gap。
     * 结果落 capability_gap，供缺口驱动出题使用。
     */
    @Transactional
    public MatchResultVO match(Long resumeId, Long jdId) {
        Resume resume = resumeService.requireOwned(resumeId);
        JobJd jd = requireOwned(jdId);
        if (StringUtils.isBlank(jd.getContent())) {
            throw BizException.param("JD 内容为空，无法匹配");
        }
        return doMatch(resume, jd.getCompany(), jd.getContent(), jdId);
    }

    /**
     * 按 JD 文本直接匹配（求职端「匹配度分析」复用）。
     * 与 {@link #match} 的区别：JD 来自市场岗位，不要求 job_jd 归属、不落 capability_gap；
     * 缓存键含公司名 + JD 文本哈希，规避不同公司岗位碰巧同文时串结果。
     */
    @Transactional
    public MatchResultVO matchText(Long resumeId, String company, String jdText) {
        Resume resume = resumeService.requireOwned(resumeId);
        if (StringUtils.isBlank(jdText)) {
            throw BizException.param("JD 内容为空，无法匹配");
        }
        return doMatch(resume, CompanyNormalizer.normalize(company), jdText, null);
    }

    /** 匹配核心：简历事件流 → match_v1 → 加权综合分。jdId 非空时同步落 capability_gap。 */
    private MatchResultVO doMatch(Resume resume, String company, String jdText, Long jdId) {
        Long resumeId = resume.getId();

        List<ResumeEvent> events = resumeEventMapper.selectList(
                Wrappers.<ResumeEvent>lambdaQuery()
                        .eq(ResumeEvent::getResumeId, resumeId)
                        .orderByAsc(ResumeEvent::getSeq));
        if (events.isEmpty()) {
            throw BizException.param("简历尚未抽取经历，请先 extract");
        }

        String textHash = md5(resume.getRawText());
        String cacheKey = jdId != null
                ? "match:" + resumeId + ":" + jdId + ":" + textHash
                : "matchText:" + md5(company) + ":" + md5(jdText) + ":" + textHash;
        String cached = null;
        try {
            cached = redisTemplate.opsForValue().get(cacheKey);
        } catch (Exception e) {
            log.warn("match cache read failed, degrade to fresh call: {}", e.getMessage());
        }
        if (cached != null) {
            try {
                MatchResultVO vo = objectMapper.readValue(cached, MatchResultVO.class);
                vo.setCommunity(companyCommunityService.resolveByNormalizedCompany(company));
                log.info("match cache hit: {}", cacheKey);
                return vo;
            } catch (Exception e) {
                log.warn("match cache corrupt, rematch: {}", e.getMessage());
            }
        }

        String eventsJson = toEventsJson(events);
        String prompt = promptLoader.render("match_v1", Map.of(
                "jd_text", jdText,
                "events_json", eventsJson));
        // 文档 10.2：匹配用 temperature=0.0
        LlmMatchResult llm = jsonGuard.callJson(prompt, LlmMatchResult.class, 0.0, 800, null, "match");
        if (llm == null || llm.getCapabilities() == null || llm.getCapabilities().isEmpty()) {
            throw BizException.model("能力匹配失败，模型未返回有效结果，请重试");
        }

        Map<Long, ResumeEvent> byId = new HashMap<>();
        for (ResumeEvent e : events) {
            byId.put(e.getId(), e);
        }

        // 落库 capability_gap（先删旧写新，保证幂等；文本匹配不落库）
        if (jdId != null) {
            gapMapper.delete(Wrappers.<CapabilityGap>lambdaQuery()
                    .eq(CapabilityGap::getResumeId, resumeId)
                    .eq(CapabilityGap::getJdId, jdId));
        }

        double totalWeight = 0;
        double coveredWeight = 0;
        List<MatchResultVO.CapabilityItem> covered = new ArrayList<>();
        List<MatchResultVO.GapItem> gaps = new ArrayList<>();

        for (LlmMatchResult.Capability c : llm.getCapabilities()) {
            Long eventId = c.getEvidenceEventId() == null ? 0L : c.getEvidenceEventId();
            String status = "covered".equals(c.getStatus()) ? "covered" : "gap";
            if ("covered".equals(status) && !byId.containsKey(eventId)) {
                // JSON 里可能填浮点被解析成 double，防呆：无 id 则降级 gap
                log.warn("match covered with unknown event id {}", eventId);
                status = "gap";
            }
            double weight = Math.max(0, Math.min(1, c.getWeight() == null ? 1.0 : c.getWeight()));
            totalWeight += weight;

            if (jdId != null) {
                CapabilityGap row = new CapabilityGap();
                row.setResumeId(resumeId);
                row.setJdId(jdId);
                row.setCapability(c.getName());
                row.setWeight(BigDecimal.valueOf(weight));
                row.setStatus(status);
                if ("covered".equals(status)) {
                    row.setEvidenceEventId(eventId);
                }
                gapMapper.insert(row);
            }

            if ("covered".equals(status)) {
                coveredWeight += weight;
                covered.add(new MatchResultVO.CapabilityItem(c.getName(), weight, eventId));
            } else {
                gaps.add(new MatchResultVO.GapItem(c.getName(), weight, c.getSuggestion()));
            }
        }

        int score = totalWeight <= 0 ? 0 : (int) Math.round(coveredWeight / totalWeight * 100);
        MatchResultVO vo = new MatchResultVO(score, covered, gaps);
        vo.setCommunity(companyCommunityService.resolveByNormalizedCompany(company));

        // 缓存 24h
        try {
            redisTemplate.opsForValue().set(cacheKey, objectMapper.writeValueAsString(vo), Duration.ofHours(24));
        } catch (Exception e) {
            log.warn("match cache write failed: {}", e.getMessage());
        }

        log.info("matched resume {} jd {}: score={} covered={} gaps={}",
                resumeId, jdId, score, covered.size(), gaps.size());
        return vo;
    }

    public List<CapabilityGap> listGaps(Long resumeId, Long jdId) {
        return gapMapper.selectList(Wrappers.<CapabilityGap>lambdaQuery()
                .eq(CapabilityGap::getResumeId, resumeId)
                .eq(CapabilityGap::getJdId, jdId)
                .orderByDesc(CapabilityGap::getWeight));
    }

    private String toEventsJson(List<ResumeEvent> events) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (ResumeEvent e : events) {
            list.add(Map.of(
                    "id", e.getId(),
                    "section", nvl(e.getSection()),
                    "title", nvl(e.getTitle()),
                    "star", Map.of(
                            "situation", nvl(e.getStarSituation()),
                            "task", nvl(e.getStarTask()),
                            "action", nvl(e.getStarAction()),
                            "result", nvl(e.getStarResult())),
                    "evidenceRef", nvl(e.getEvidenceRef())));
        }
        try {
            return objectMapper.writeValueAsString(list);
        } catch (Exception e) {
            throw BizException.server("事件序列化失败");
        }
    }

    private String md5(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest((text == null ? "" : text).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf((text == null ? "" : text).hashCode());
        }
    }

    private String nvl(String s) {
        return s == null ? "" : s;
    }
}