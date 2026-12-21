package com.example.ai_interview.forum;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ai_interview.auth.User;
import com.example.ai_interview.auth.UserMapper;
import com.example.ai_interview.common.BizException;
import com.example.ai_interview.common.UserContext;
import com.example.ai_interview.market.MarketSystemMessage;
import com.example.ai_interview.market.MarketSystemMessageMapper;
import io.micrometer.common.util.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 讨论区核心服务（M5 13.6 节）：
 * 发帖（AI 审核/脱敏/限流）、列表（多城市/公司/话题/关键词复用同一接口）、详情、评论、收藏、举报。
 */
@Service
public class ForumService {

    private static final Logger log = LoggerFactory.getLogger(ForumService.class);

    private static final List<String> TAGS = List.of("avoid", "interview", "ask");
    private static final Set<String> CLAIM_TYPES = Set.of("firsthand", "heard", "rumor");
    private static final List<String> REPORT_REASONS = List.of(
            "false_info", "attack", "privacy", "ad", "other");

    /** 用户收藏上限 */
    private static final int FAVORITE_CAP = 500;
    /** 关键词最少/最多长度（说明书 13.6：2-50 字） */
    private static final int KEYWORD_MIN = 2;
    private static final int KEYWORD_MAX = 50;

    private final ForumPostMapper postMapper;
    private final ForumCommentMapper commentMapper;
    private final ForumFavoriteMapper favoriteMapper;
    private final ForumReportMapper reportMapper;
    private final UserCityFollowMapper cityFollowMapper;
    private final CompanyService companyService;
    private final CityCatalog cityCatalog;
    private final ModerationService moderationService;
    private final ForumRateLimiter rateLimiter;
    private final UserMapper userMapper;
    private final com.example.ai_interview.auth.AdminGuard adminGuard;
    private final MarketSystemMessageMapper systemMessageMapper;

    public ForumService(ForumPostMapper postMapper, ForumCommentMapper commentMapper,
                        ForumFavoriteMapper favoriteMapper, ForumReportMapper reportMapper,
                        UserCityFollowMapper cityFollowMapper, CompanyService companyService,
                        CityCatalog cityCatalog, ModerationService moderationService,
                        ForumRateLimiter rateLimiter, UserMapper userMapper,
                        com.example.ai_interview.auth.AdminGuard adminGuard,
                        MarketSystemMessageMapper systemMessageMapper) {
        this.postMapper = postMapper;
        this.commentMapper = commentMapper;
        this.favoriteMapper = favoriteMapper;
        this.reportMapper = reportMapper;
        this.cityFollowMapper = cityFollowMapper;
        this.companyService = companyService;
        this.cityCatalog = cityCatalog;
        this.moderationService = moderationService;
        this.rateLimiter = rateLimiter;
        this.userMapper = userMapper;
        this.adminGuard = adminGuard;
        this.systemMessageMapper = systemMessageMapper;
    }

    // ---------- 管理员：论坛管理 ----------

    /** 管理员：帖子列表（按状态筛选 pending/published/rejected/deleted，支持关键词）。 */
    public PageResult<PostVO> adminPosts(int page, int size, String status, String keyword) {
        adminGuard.requireAdmin();
        normalizePage(page, size);
        String kw = keyword == null ? null : keyword.trim();
        if (kw != null && (kw.length() < KEYWORD_MIN || kw.length() > KEYWORD_MAX)) {
            throw BizException.param("搜索关键词需 2-50 字");
        }
        QueryWrapper<ForumPost> wrapper = Wrappers.query();
        if (status != null && !status.isBlank() && !"all".equals(status)) {
            wrapper.eq("status", status.trim());
        }
        if (kw != null && !kw.isEmpty()) {
            wrapper.and(q -> q.like("title", kw).or().like("content", kw));
        }
        wrapper.orderByDesc("id");
        Page<ForumPost> p = postMapper.selectPage(new Page<>(page, size), wrapper);
        return toPageResult(p, null, null);
    }

    /** 管理员：任意状态帖子详情（含作者昵称）。 */
    public PostDetailVO adminPostDetail(Long id) {
        adminGuard.requireAdmin();
        ForumPost post = postMapper.selectById(id);
        if (post == null) {
            throw BizException.param("帖子不存在");
        }
        List<Company> companies = post.getCompanyId() == null ? List.of()
                : companyService.findBatch(Set.of(post.getCompanyId()));
        Company company = companies.isEmpty() ? null : companies.get(0);
        PostDetailVO vo = new PostDetailVO();
        vo.setId(post.getId());
        vo.setCompanyId(post.getCompanyId());
        vo.setCompanyName(company == null ? null : company.getName());
        vo.setIndustry(company == null ? null : company.getIndustry());
        vo.setJobTitle(post.getJobTitle());
        vo.setTag(post.getTag());
        vo.setTitle(post.getTitle());
        vo.setContent(post.getContent());
        vo.setProvince(post.getProvince());
        vo.setCity(post.getCity());
        vo.setClaimType(post.getClaimType());
        vo.setAuthorId(post.getUserId());
        vo.setAuthorNickname(nicknameOf(post.getUserId()));
        vo.setLikeCount(post.getLikeCount());
        vo.setCommentCount(post.getCommentCount());
        vo.setStatus(post.getStatus());
        vo.setAuditReason(post.getAuditReason());
        vo.setCreatedAt(post.getCreatedAt());
        return vo;
    }

    /** 管理员：审核帖子。action=approve→published；reject→rejected（reason 必填）。 */
    @Transactional
    public PostVO adminAuditPost(Long id, String action, String reason) {
        adminGuard.requireAdmin();
        ForumPost post = postMapper.selectById(id);
        if (post == null) {
            throw BizException.param("帖子不存在");
        }
        if (!"pending".equals(post.getStatus())) {
            throw BizException.param("仅待审核帖子可执行审核操作");
        }
        if ("approve".equals(action)) {
            post.setStatus("published");
            post.setAuditReason(null);
        } else if ("reject".equals(action)) {
            if (reason == null || reason.isBlank()) {
                throw BizException.param("拒绝时请填写原因");
            }
            post.setStatus("rejected");
            post.setAuditReason(reason.trim());
        } else {
            throw BizException.param("审核动作非法");
        }
        postMapper.updateById(post);
        return toVO(post, companyNameMap(
                post.getCompanyId() == null ? Set.of() : Set.of(post.getCompanyId())).get(post.getCompanyId()),
                nicknameOf(post.getUserId()), false);
    }

    /** 管理员：帖子下架（published→offline，需填写原因）。 */
    @Transactional
    public PostVO adminOfflinePost(Long id, String reason) {
        adminGuard.requireAdmin();
        ForumPost post = postMapper.selectById(id);
        if (post == null) {
            throw BizException.param("帖子不存在");
        }
        if (!"published".equals(post.getStatus())) {
            throw BizException.param("仅已发布帖子可下架");
        }
        if (reason == null || reason.isBlank()) {
            throw BizException.param("下架请填写原因");
        }
        post.setStatus("offline");
        post.setAuditReason(reason.trim());
        postMapper.updateById(post);
        return toVO(post, companyNameMap(
                post.getCompanyId() == null ? Set.of() : Set.of(post.getCompanyId())).get(post.getCompanyId()),
                nicknameOf(post.getUserId()), false);
    }

    /** 管理员：举报列表（open待处理 / done已处理）。 */
    public PageResult<Map<String, Object>> adminReports(int page, int size, String status) {
        adminGuard.requireAdmin();
        normalizePage(page, size);
        QueryWrapper<ForumReport> wrapper = Wrappers.query();
        if (status != null && !status.isBlank() && !"all".equals(status)) {
            wrapper.eq("status", status.trim());
        }
        wrapper.orderByAsc("status").orderByDesc("id");
        Page<ForumReport> p = reportMapper.selectPage(new Page<>(page, size), wrapper);
        List<Map<String, Object>> records = new ArrayList<>();
        for (ForumReport r : p.getRecords()) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", r.getId());
            m.put("targetType", r.getTargetType());
            m.put("targetId", r.getTargetId());
            m.put("reason", r.getReason());
            m.put("detail", r.getDetail());
            m.put("reporterId", r.getReporterId());
            m.put("status", r.getStatus());
            m.put("createdAt", r.getCreatedAt());
            // 附带目标帖子标题（帖子/评论均落在帖子维度）
            if ("post".equals(r.getTargetType())) {
                ForumPost target = postMapper.selectById(r.getTargetId());
                if (target != null) {
                    m.put("targetTitle", target.getTitle());
                }
            } else if ("comment".equals(r.getTargetType())) {
                ForumComment c = commentMapper.selectById(r.getTargetId());
                if (c != null) {
                    ForumPost target = postMapper.selectById(c.getPostId());
                    m.put("targetTitle", target == null ? "帖子已删除" : target.getTitle());
                }
            }
            records.add(m);
        }
        return new PageResult<>(records, p.getTotal(), p.getCurrent(), p.getSize());
    }

    /** 管理员：处理举报。action=ok（举报通过，下架目标）/ ignore（举报不通过，内容保留），reason 为处理意见。 */
    @Transactional
    public void adminReportAction(Long id, String action, String reason) {
        adminGuard.requireAdmin();
        ForumReport report = reportMapper.selectById(id);
        if (report == null) {
            throw BizException.param("举报不存在");
        }
        if (!"open".equals(report.getStatus())) {
            throw BizException.param("该举报已处理，请勿重复操作");
        }
        if (!"ok".equals(action) && !"ignore".equals(action)) {
            throw BizException.param("处理动作非法");
        }
        String why = (reason == null || reason.isBlank())
                ? ("ok".equals(action) ? "违反社区规范" : "未发现违规行为")
                : reason.trim();

        // 被举报内容与作者（被举报方）
        Long authorId = null;
        String targetDesc = "相关内容";
        if ("post".equals(report.getTargetType())) {
            ForumPost post = postMapper.selectById(report.getTargetId());
            if (post != null) {
                authorId = post.getUserId();
                targetDesc = "帖子《" + post.getTitle() + "》";
                if ("ok".equals(action) && "published".equals(post.getStatus())) {
                    post.setStatus("offline");
                    post.setAuditReason("举报下架：" + why);
                    postMapper.updateById(post);
                }
            }
        } else if ("comment".equals(report.getTargetType())) {
            ForumComment comment = commentMapper.selectById(report.getTargetId());
            if (comment != null) {
                authorId = comment.getUserId();
                targetDesc = "评论内容";
                if ("ok".equals(action) && "published".equals(comment.getStatus())) {
                    comment.setStatus("deleted");
                    commentMapper.updateById(comment);
                }
            }
        }

        // 无论举报通过与否，均向举报方与被举报方发送系统消息
        boolean approved = "ok".equals(action);
        if (report.getReporterId() != null) {
            sendReportNotice(report.getReporterId(), report.getTargetId(),
                    approved
                            ? "您提交的举报已审核通过，被举报内容已下架。处理意见：" + why
                            : "您提交的举报经人工复核后判定为「举报不通过」，理由：" + why + "。相关内容保持正常展示。如有疑问可联系平台管理员。");
        }
        if (authorId != null && !authorId.equals(report.getReporterId())) {
            sendReportNotice(authorId, report.getTargetId(),
                    approved
                            ? "您的" + targetDesc + "被举报并经审核后已下架。处理意见：" + why
                            : "针对您的" + targetDesc + "的举报经人工复核不成立，内容保持正常展示。理由：" + why);
        }
        report.setStatus("done");
        reportMapper.updateById(report);
    }

    /** 发送系统消息（举报处理结果，发给举报方或被举报方）。 */
    private void sendReportNotice(Long userId, Long targetId, String content) {
        MarketSystemMessage msg = new MarketSystemMessage();
        msg.setUserId(userId);
        msg.setContent(content);
        msg.setType("notice");
        msg.setLinkType("post");
        msg.setLinkId(targetId);
        msg.setRead(false);
        msg.setCreatedAt(LocalDateTime.now());
        systemMessageMapper.insert(msg);
    }

    // ---------- 发帖 ----------

    /** 发帖：限流 → 公司解析 → AI 审核（pass/mask/hold）→ 落库。 */
    @Transactional
    public PostVO createPost(PostCreateRequest req) {
        Long userId = UserContext.getUserId();
        rateLimiter.checkDaily(userId, "post", 5, "每日最多发布 5 条帖子");

        if (!TAGS.contains(req.getTag())) {
            throw BizException.param("帖子分类非法，仅支持 avoid/interview/ask");
        }
        if (StringUtils.isBlank(req.getTitle()) || req.getTitle().trim().length() > 120) {
            throw BizException.param("标题必填，且不超过 120 字");
        }
        if (StringUtils.isBlank(req.getContent())) {
            throw BizException.param("正文不能为空");
        }
        if (req.getClaimType() != null && !CLAIM_TYPES.contains(req.getClaimType())) {
            throw BizException.param("信息出处非法，仅支持 firsthand/heard/rumor");
        }

        // 城市白名单校验 + 归属省份推导
        String city = cityCatalog.normalize(req.getCity());
        cityCatalog.requireValid(city);
        String province = StringUtils.isBlank(req.getProvince()) ? cityCatalog.provinceOf(city) : req.getProvince().trim();

        // 公司解析：companyId 优先，否则按公司名查/建
        Company company;
        if (req.getCompanyId() != null) {
            company = companyService.require(req.getCompanyId());
        } else if (StringUtils.isNotBlank(req.getCompanyName())) {
            company = companyService.ensureByName(req.getCompanyName(), province, city);
        } else {
            throw BizException.param("请选择公司或填写公司名");
        }

        // 双通道合规审核：本地敏感词/脱敏 + AI moderation_v1
        ModerationService.ModerationResult m = moderationService.moderate(req.getTag(), req.getTitle(), req.getContent());

        ForumPost post = new ForumPost();
        post.setUserId(userId);
        post.setCompanyId(company.getId());
        post.setJobTitle(trimToNull(req.getJobTitle()));
        post.setTag(req.getTag());
        if ("mask".equals(m.action)) {
            // 脱敏版落库：标题/正文各自按 PII 规则打码，A 字段留原文由前端展示前自行估计
            post.setTitle(moderationService.mask(req.getTitle()).trim());
            post.setContent(moderationService.mask(req.getContent()));
        } else {
            post.setTitle(req.getTitle().trim());
            post.setContent(req.getContent());
        }
        post.setProvince(province);
        post.setCity(city);
        post.setClaimType(req.getClaimType());
        post.setLikeCount(0);
        post.setCommentCount(0);
        post.setCreatedAt(LocalDateTime.now());
        if ("hold".equals(m.action)) {
            post.setStatus("pending");
            post.setAuditReason(m.reason);
        } else {
            post.setStatus("published");
            post.setAuditReason("mask".equals(m.action) ? "含手机号/身份证等信息，已自动脱敏" : null);
        }
        postMapper.insert(post);
        log.info("post created: id={} user={} company={} status={}", post.getId(), userId, company.getId(), post.getStatus());
        return toVO(post, company.getName(), nicknameOf(userId), true);
    }

    // ---------- 列表 / 搜索 ----------

    /**
     * 帖子列表（阅读/搜索复用）：
     * cities 多城市逗号分隔（白名单校验后统一补"市"）；companyId/tag 精确过滤；
     * keyword 非空走搜索（标题/正文/公司名命中，标题命中优先、按发布时间倒序），并生成 snippet。
     */
    public PageResult<PostVO> listPosts(List<String> cities, Long companyId, String tag,
                                        String keyword, int page, int size) {
        normalizePage(page, size);
        List<String> cityList = normalizeCities(cities);

        if (tag != null && !TAGS.contains(tag)) {
            throw BizException.param("帖子分类非法");
        }
        Long current = UserContext.getUserId();

        QueryWrapper<ForumPost> wrapper = Wrappers.query();
        wrapper.eq("status", "published");
        if (!cityList.isEmpty()) {
            wrapper.in("city", cityList);
        }
        if (companyId != null) {
            wrapper.eq("company_id", companyId);
        }
        if (tag != null) {
            wrapper.eq("tag", tag);
        }

        String kw = keyword == null ? null : keyword.trim();
        boolean search = kw != null && !kw.isEmpty();
        Map<String, Object> extra = new HashMap<>();
        if (search) {
            if (kw.length() < KEYWORD_MIN || kw.length() > KEYWORD_MAX) {
                throw BizException.param("搜索关键词需 2-50 字");
            }
            if (current != null) {
                // 每用户 1 秒 1 次；匿名用户共享 0 号桶，仅执行每日上限，避免并发误伤
                rateLimiter.checkWindow(current, "search", 1, 1, "搜索过于频繁，请 1 秒后再试");
            }
            rateLimiter.checkDaily(current == null ? 0L : current, "search", 200, "今日搜索次数已达上限");
            // 多词全部命中：词间 AND，词内 标题∨正文∨公司名
            String[] words = kw.split("\\s+");
            for (String w : words) {
                String escaped = escapeLike(w);
                String companyIds = companyNameHits(w);
                wrapper.and(q -> {
                    q.like("title", w).or().like("content", w);
                    if (!companyIds.isEmpty()) {
                        q.or().inSql("company_id", companyIds);
                    }
                });
            }
            // 标题命中优先于此关键词，其次按发布时间倒序
            String orderEscaped = escapeLike(words[0]);
            wrapper.orderByDesc(true, "(title LIKE CONCAT('%','" + orderEscaped + "','%'))")
                    .orderByDesc("created_at");
            extra.put("keyword", kw);
        } else {
            wrapper.orderByDesc("created_at");
        }

        Page<ForumPost> p = postMapper.selectPage(new Page<>(page, size), wrapper);
        return toPageResult(p, current, extra);
    }

    /** 关键词命中公司名 → 返回匹配 company_id 列表（作为 OR 分支）。 */
    private String companyNameHits(String word) {
        List<CompanyVO> companies = companyService.search(word);
        if (companies.isEmpty()) {
            return "";
        }
        return companies.stream().map(c -> String.valueOf(c.getId())).collect(Collectors.joining(","));
    }

    // ---------- 详情 ----------

    /** 我发布的帖子（过滤已删除，含 published/pending/rejected/offline，带审核原因；支持关键词搜索）。 */
    public PageResult<PostVO> listMine(int page, int size, String keyword) {
        normalizePage(page, size);
        Long current = UserContext.getUserId();
        if (current == null) {
            throw BizException.unauthorized("未登录或 token 缺失");
        }
        String kw = keyword == null ? null : keyword.trim();
        if (kw != null && (kw.length() < KEYWORD_MIN || kw.length() > KEYWORD_MAX)) {
            throw BizException.param("搜索关键词需 2-50 字");
        }
        QueryWrapper<ForumPost> wrapper = Wrappers.query();
        wrapper.eq("user_id", current).ne("status", "deleted");
        if (kw != null && !kw.isEmpty()) {
            wrapper.and(q -> q.like("title", kw).or().like("content", kw));
        }
        wrapper.orderByDesc("id");
        Page<ForumPost> p = postMapper.selectPage(new Page<>(page, size), wrapper);
        return toPageResult(p, current, null);
    }

    /** 用户删除自己发布的帖子（软删除 status=deleted，保留历史数据可追溯）。 */
    @Transactional
    public void deleteMyPost(Long postId) {
        Long userId = UserContext.getUserId();
        ForumPost post = postMapper.selectById(postId);
        if (post == null || !userId.equals(post.getUserId())) {
            throw BizException.param("帖子不存在或无权删除");
        }
        if ("deleted".equals(post.getStatus())) {
            throw BizException.param("帖子已删除");
        }
        post.setStatus("deleted");
        post.setAuditReason("用户已删除");
        postMapper.updateById(post);
    }

    /** 用户下架自己发布的帖子（published→offline，仅作者本人）。 */
    @Transactional
    public PostVO offlineMyPost(Long postId) {
        Long userId = UserContext.getUserId();
        ForumPost post = postMapper.selectById(postId);
        if (post == null || userId == null || !userId.equals(post.getUserId())) {
            throw BizException.param("帖子不存在或无权下架");
        }
        if ("deleted".equals(post.getStatus())) {
            throw BizException.param("帖子已删除");
        }
        if (!"published".equals(post.getStatus())) {
            throw BizException.param("仅已发布的帖子可下架");
        }
        post.setStatus("offline");
        post.setAuditReason("用户主动下架");
        postMapper.updateById(post);
        return toVO(post, companyNameMap(
                post.getCompanyId() == null ? Set.of() : Set.of(post.getCompanyId())).get(post.getCompanyId()),
                nicknameOf(post.getUserId()), false);
    }

    /** 用户编辑自己已下架或被驳回的帖子：校验归属与状态 → AI 审核（脱敏/拦截）→ 重新发布或进入人工审核。 */
    @Transactional
    public PostVO updateMyPost(Long postId, PostCreateRequest req) {
        Long userId = UserContext.getUserId();
        ForumPost post = postMapper.selectById(postId);
        if (post == null || userId == null || !userId.equals(post.getUserId())) {
            throw BizException.param("帖子不存在或无权编辑");
        }
        if (!"offline".equals(post.getStatus()) && !"rejected".equals(post.getStatus())) {
            throw BizException.param("仅已下架或被驳回的帖子可编辑");
        }
        if (!TAGS.contains(req.getTag())) {
            throw BizException.param("帖子分类非法，仅支持 avoid/interview/ask");
        }
        if (StringUtils.isBlank(req.getTitle()) || req.getTitle().trim().length() > 120) {
            throw BizException.param("标题必填，且不超过 120 字");
        }
        if (StringUtils.isBlank(req.getContent())) {
            throw BizException.param("正文不能为空");
        }
        if (StringUtils.isNotBlank(req.getClaimType()) && !CLAIM_TYPES.contains(req.getClaimType())) {
            throw BizException.param("信息出处非法，仅支持 firsthand/heard/rumor");
        }
        // 公司：显式 companyId 优先；否则若填写了与现绑定公司不同的公司名则按名查/建；否则保留原绑定公司
        Company company;
        String reqCompanyName = trimToNull(req.getCompanyName());
        if (req.getCompanyId() != null) {
            company = companyService.require(req.getCompanyId());
        } else if (reqCompanyName != null && !reqCompanyName.equals(companyNameOf(post.getCompanyId()))) {
            company = companyService.ensureByName(reqCompanyName, post.getProvince(), post.getCity());
        } else if (post.getCompanyId() != null) {
            company = companyService.require(post.getCompanyId());
        } else {
            throw BizException.param("请选择公司或填写公司名");
        }
        // 城市/省份：未传时保留原值，传入则白名单校验
        String city = post.getCity();
        String province = post.getProvince();
        if (StringUtils.isNotBlank(req.getCity())) {
            city = cityCatalog.normalize(req.getCity());
            cityCatalog.requireValid(city);
            province = StringUtils.isBlank(req.getProvince()) ? cityCatalog.provinceOf(city) : req.getProvince().trim();
        }
        // 与发帖一致的合规审核：本地敏感词/脱敏 + AI moderation_v1
        ModerationService.ModerationResult m = moderationService.moderate(req.getTag(), req.getTitle(), req.getContent());
        post.setCompanyId(company.getId());
        post.setTag(req.getTag());
        if (req.getJobTitle() != null) {
            post.setJobTitle(trimToNull(req.getJobTitle()));
        }
        post.setCity(city);
        post.setProvince(province);
        if (StringUtils.isNotBlank(req.getClaimType())) {
            post.setClaimType(req.getClaimType());
        }
        if ("mask".equals(m.action)) {
            post.setTitle(moderationService.mask(req.getTitle()).trim());
            post.setContent(moderationService.mask(req.getContent()));
        } else {
            post.setTitle(req.getTitle().trim());
            post.setContent(req.getContent());
        }
        if ("hold".equals(m.action)) {
            post.setStatus("pending");
            post.setAuditReason(m.reason);
        } else {
            post.setStatus("published");
            post.setAuditReason("mask".equals(m.action) ? "含手机号/身份证等信息，已自动脱敏" : null);
        }
        postMapper.updateById(post);
        // updateById 默认忽略 null 字段，这里显式写入 audit_reason 以清空旧的驳回/下架原因
        postMapper.update(null, Wrappers.<ForumPost>lambdaUpdate()
                .eq(ForumPost::getId, postId)
                .set(ForumPost::getAuditReason, post.getAuditReason()));
        log.info("post updated by owner: id={} user={} status={}", postId, userId, post.getStatus());
        return toVO(post, company.getName(), nicknameOf(userId), false);
    }

    /** 详情：仅 published 对公众可见；作者本人可看自己的 pending。 */
    public PostDetailVO getPostDetail(Long id) {
        ForumPost post = postMapper.selectById(id);
        if (post == null) {
            throw BizException.param("帖子不存在");
        }
        Long current = UserContext.getUserId();
        boolean authed = current != null;
        boolean isOwner = authed && current.equals(post.getUserId());
        if (!"published".equals(post.getStatus()) && !isOwner) {
            throw BizException.param("帖子不存在或审核中不可见");
        }
        List<Company> companies = post.getCompanyId() == null ? List.of()
                : companyService.findBatch(Set.of(post.getCompanyId()));
        Company company = companies.isEmpty() ? null : companies.get(0);
        String nickname = nicknameOf(post.getUserId());
        boolean favorited = authed && favoriteMapper.selectCount(
                Wrappers.<ForumFavorite>lambdaQuery()
                        .eq(ForumFavorite::getUserId, current)
                        .eq(ForumFavorite::getPostId, id)) > 0;

        PostDetailVO vo = new PostDetailVO();
        vo.setId(post.getId());
        vo.setCompanyId(post.getCompanyId());
        vo.setCompanyName(company == null ? null : company.getName());
        vo.setIndustry(company == null ? null : company.getIndustry());
        vo.setJobTitle(post.getJobTitle());
        vo.setTag(post.getTag());
        vo.setTitle(post.getTitle());
        vo.setContent(post.getContent());
        vo.setProvince(post.getProvince());
        vo.setCity(post.getCity());
        vo.setClaimType(post.getClaimType());
        vo.setAuthorId(post.getUserId());
        vo.setAuthorNickname(nickname);
        vo.setLikeCount(post.getLikeCount());
        vo.setCommentCount(post.getCommentCount());
        vo.setFavorited(favorited);
        vo.setStatus(post.getStatus());
        vo.setAuditReason(post.getAuditReason());
        vo.setCreatedAt(post.getCreatedAt());
        return vo;
    }

    // ---------- 评论 ----------

    @Transactional
    public CommentVO createComment(Long postId, CommentCreateRequest req) {
        Long userId = UserContext.getUserId();
        rateLimiter.checkDaily(userId, "comment", 50, "每日最多评论 50 条");

        ForumPost post = postMapper.selectById(postId);
        if (post == null || !"published".equals(post.getStatus())) {
            throw BizException.param("帖子不存在或不可评论");
        }
        if (StringUtils.isBlank(req.getContent()) || req.getContent().trim().length() > 1000) {
            throw BizException.param("评论必填，且不超过 1000 字");
        }

        ModerationService.ModerationResult m = moderationService.moderate(null, "", req.getContent());
        ForumComment comment = new ForumComment();
        comment.setPostId(postId);
        comment.setUserId(userId);
        comment.setContent(m.action.equals("mask") && m.maskedText != null ? m.maskedText : req.getContent().trim());
        comment.setStatus("hold".equals(m.action) ? "pending" : "published");
        comment.setCreatedAt(LocalDateTime.now());
        commentMapper.insert(comment);

        // 已发布的评论才累计计数
        if ("published".equals(comment.getStatus())) {
            postMapper.update(null, Wrappers.<ForumPost>lambdaUpdate()
                    .eq(ForumPost::getId, postId)
                    .setSql("comment_count = comment_count + 1"));
        }
        CommentVO vo = new CommentVO();
        vo.setId(comment.getId());
        vo.setPostId(postId);
        vo.setAuthorId(userId);
        vo.setAuthorNickname(nicknameOf(userId));
        vo.setContent(comment.getContent());
        vo.setStatus(comment.getStatus());
        vo.setCreatedAt(comment.getCreatedAt());
        return vo;
    }

    /** 评论列表：已发布帖子对所有人可见；作者本人可查看自己下架/被驳回/待审核帖子的评论。 */
    public PageResult<CommentVO> listComments(Long postId, int page, int size) {
        normalizePage(page, size);
        ForumPost post = postMapper.selectById(postId);
        Long current = UserContext.getUserId();
        boolean owner = post != null && current != null && current.equals(post.getUserId());
        if (post == null || (!"published".equals(post.getStatus()) && !owner)) {
            throw BizException.param("帖子不存在或不可评论");
        }
        Page<ForumComment> p = commentMapper.selectPage(new Page<>(page, size),
                Wrappers.<ForumComment>lambdaQuery()
                        .eq(ForumComment::getPostId, postId)
                        .eq(ForumComment::getStatus, "published")
                        .orderByAsc(ForumComment::getId));
        List<CommentVO> records = new ArrayList<>();
        for (ForumComment c : p.getRecords()) {
            CommentVO vo = new CommentVO();
            vo.setId(c.getId());
            vo.setPostId(c.getPostId());
            vo.setAuthorId(c.getUserId());
            vo.setAuthorNickname(nicknameOf(c.getUserId()));
            vo.setContent(c.getContent());
            vo.setStatus(c.getStatus());
            vo.setCreatedAt(c.getCreatedAt());
            records.add(vo);
        }
        return new PageResult<>(records, p.getTotal(), p.getCurrent(), p.getSize());
    }

    // ---------- 收藏 ----------

    /** 收藏：uk_user_post 唯一键兜底幂等（不先查后插）；上限 500 条。 */
    @Transactional
    public void favorite(Long postId) {
        Long userId = UserContext.getUserId();
        ForumPost post = postMapper.selectById(postId);
        if (post == null || !"published".equals(post.getStatus())) {
            throw BizException.param("帖子不存在或不可收藏");
        }
        long count = favoriteMapper.selectCount(
                Wrappers.<ForumFavorite>lambdaQuery().eq(ForumFavorite::getUserId, userId));
        if (count >= FAVORITE_CAP) {
            throw BizException.param("收藏已达上限 " + FAVORITE_CAP + " 条");
        }
        ForumFavorite fav = new ForumFavorite();
        fav.setUserId(userId);
        fav.setPostId(postId);
        fav.setCreatedAt(LocalDateTime.now());
        try {
            favoriteMapper.insert(fav);
        } catch (DuplicateKeyException e) {
            // 重复收藏视为成功（幂等）
            log.debug("favorite duplicate ignored: user={} post={}", userId, postId);
        }
    }

    /** 取消收藏：幂等删除。 */
    @Transactional
    public void unfavorite(Long postId) {
        favoriteMapper.delete(Wrappers.<ForumFavorite>lambdaQuery()
                .eq(ForumFavorite::getUserId, UserContext.getUserId())
                .eq(ForumFavorite::getPostId, postId));
    }

    /**
     * 我的收藏：按收藏时间倒序；仅返回当前公开可见（published）的帖子，
     * 已删除、已下架、审核中/被驳回的帖子不再出现在收藏列表（避免出现无法打开的占位卡片）。
     * 支持分类（tag=避免/面经/提问）与关键词搜索（标题/正文）。
     */
    public PageResult<FavoriteVO> listFavorites(int page, int size, String tag, String keyword) {
        normalizePage(page, size);
        Long userId = UserContext.getUserId();
        if (tag != null && !TAGS.contains(tag)) {
            throw BizException.param("无效的分类：" + tag);
        }
        String kw = keyword == null ? null : keyword.trim();
        if (kw != null && (kw.length() < KEYWORD_MIN || kw.length() > KEYWORD_MAX)) {
            throw BizException.param("搜索关键词需 2-50 字");
        }
        QueryWrapper<ForumFavorite> wrapper = Wrappers.query();
        wrapper.eq("user_id", userId);
        // 仅保留仍处于 published 状态的帖子（已删除/下架/驳回/审核中均不再展示），SQL 层过滤保证分页总数准确
        wrapper.inSql("post_id", "SELECT id FROM forum_post WHERE status = 'published'");
        if (tag != null && !tag.isEmpty()) {
            wrapper.inSql("post_id", "SELECT id FROM forum_post WHERE tag = '" + tag + "'");
        }
        if (kw != null && !kw.isEmpty()) {
            String like = escapeLike(kw);
            wrapper.inSql("post_id",
                    "SELECT id FROM forum_post WHERE title LIKE '%" + like + "%' OR content LIKE '%" + like + "%'");
        }
        wrapper.orderByDesc("created_at");
        Page<ForumFavorite> p = favoriteMapper.selectPage(new Page<>(page, size), wrapper);
        List<FavoriteVO> records = new ArrayList<>();
        if (!p.getRecords().isEmpty()) {
            List<Long> postIds = p.getRecords().stream().map(ForumFavorite::getPostId).toList();
            List<ForumPost> posts = postMapper.selectBatchIds(postIds);
            Map<Long, ForumPost> byId = new HashMap<>();
            for (ForumPost post : posts) {
                byId.put(post.getId(), post);
            }
            Map<Long, String> companyNames = companyNames(byId.values());
            for (ForumFavorite fav : p.getRecords()) {
                ForumPost post = byId.get(fav.getPostId());
                if (post == null || !"published".equals(post.getStatus())) {
                    continue;
                }
                FavoriteVO vo = new FavoriteVO();
                vo.setPostId(fav.getPostId());
                vo.setCollectedAt(fav.getCreatedAt());
                vo.setStatus(post.getStatus());
                vo.setPostTitle(post.getTitle());
                vo.setPostTag(post.getTag());
                vo.setCompanyName(companyNames.get(post.getCompanyId()));
                vo.setCity(post.getCity());
                vo.setCommentCount(post.getCommentCount());
                vo.setLikeCount(post.getLikeCount());
                vo.setCreatedAt(post.getCreatedAt());
                vo.setCompanyId(post.getCompanyId());
                records.add(vo);
            }
        }
        return new PageResult<>(records, p.getTotal(), p.getCurrent(), p.getSize());
    }

    // ---------- 举报 ----------

    @Transactional
    public void report(ReportRequest req) {
        Long userId = UserContext.getUserId();
        if (!"post".equals(req.getTargetType()) && !"comment".equals(req.getTargetType())) {
            throw BizException.param("举报对象类型非法");
        }
        if (req.getReason() == null || !REPORT_REASONS.contains(req.getReason())) {
            throw BizException.param("举报理由非法");
        }
        Long targetId = req.getTargetId();
        if (targetId == null) {
            throw BizException.param("举报对象 ID 不能为空");
        }
        if ("post".equals(req.getTargetType())) {
            ForumPost targetPost = postMapper.selectById(targetId);
            if (targetPost == null || "deleted".equals(targetPost.getStatus())) {
                throw BizException.param("举报的帖子不存在");
            }
        } else {
            ForumComment targetComment = commentMapper.selectById(targetId);
            if (targetComment == null || !"published".equals(targetComment.getStatus())) {
                throw BizException.param("举报的评论不存在");
            }
        }
        Long dup = reportMapper.selectCount(Wrappers.<ForumReport>lambdaQuery()
                .eq(ForumReport::getReporterId, userId)
                .eq(ForumReport::getTargetType, req.getTargetType())
                .eq(ForumReport::getTargetId, targetId)
                .eq(ForumReport::getStatus, "open"));
        if (dup != null && dup > 0) {
            throw BizException.param("您已举报过该内容，请勿重复提交");
        }
        ForumReport report = new ForumReport();
        report.setTargetType(req.getTargetType());
        report.setTargetId(targetId);
        report.setReason(req.getReason());
        report.setDetail(trimToNull(req.getDetail()));
        report.setReporterId(userId);
        report.setStatus("open");
        report.setCreatedAt(LocalDateTime.now());
        reportMapper.insert(report);
        log.info("report created: type={} target={} by={}", req.getTargetType(), targetId, userId);
    }

    // ---------- 关注城市（内部供 UserCityController 复用） ----------

    /** 省-市白名单树（接口返回原始结构，供前端初始化城市选择器）。 */
    public List<java.util.Map<String, Object>> cityTree() {
        return cityCatalog.listProvinces();
    }

    public List<CityFollowVO> listMyCities() {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            return List.of();
        }
        List<UserCityFollow> rows = cityFollowMapper.selectList(Wrappers.<UserCityFollow>lambdaQuery()
                .eq(UserCityFollow::getUserId, userId)
                .orderByDesc(UserCityFollow::getSortNo)
                .orderByDesc(UserCityFollow::getId));
        List<CityFollowVO> out = new ArrayList<>();
        for (UserCityFollow r : rows) {
            CityFollowVO vo = new CityFollowVO();
            vo.setProvince(r.getProvince());
            vo.setCity(r.getCity());
            out.add(vo);
        }
        return out;
    }

    /** 关注城市整体替换：白名单校验 + 最多 5 个 + 去重。 */
    @Transactional
    public List<CityFollowVO> replaceMyCities(List<String> cities) {
        Long userId = UserContext.getUserId();
        List<String> normalized = normalizeCities(cities);
        if (normalized.size() > 5) {
            throw BizException.param("最多关注 5 个城市");
        }
        cityFollowMapper.delete(Wrappers.<UserCityFollow>lambdaQuery()
                .eq(UserCityFollow::getUserId, userId));
        int sortNo = 0;
        for (String city : normalized) {
            UserCityFollow row = new UserCityFollow();
            row.setUserId(userId);
            row.setProvince(cityCatalog.provinceOf(city));
            row.setCity(city);
            row.setSortNo(sortNo++);
            row.setCreatedAt(LocalDateTime.now());
            cityFollowMapper.insert(row);
        }
        return listMyCities();
    }

    // ---------- 组装 ----------

    private PageResult<PostVO> toPageResult(Page<ForumPost> p, Long current, Map<String, Object> extra) {
        List<ForumPost> rows = p.getRecords();
        List<PostVO> records = new ArrayList<>(rows.size());
        if (!rows.isEmpty()) {
            List<Long> postIds = rows.stream().map(ForumPost::getId).toList();
            Set<Long> liked = favSet(current, postIds);
            Map<Long, String> companyNames = companyNames(rows);
            Map<Long, String> nicknames = nicknames(rows.stream().map(ForumPost::getUserId).toList());
            String keyword = extra == null ? null : (String) extra.get("keyword");
            for (ForumPost post : rows) {
                PostVO vo = toVO(post,
                        companyNames.get(post.getCompanyId()),
                        nicknames.get(post.getUserId()),
                        liked.contains(post.getId()));
                if (keyword != null) {
                    vo.setSnippet(snippetOf(post, keyword));
                }
                records.add(vo);
            }
        }
        return new PageResult<>(records, p.getTotal(), p.getCurrent(), p.getSize());
    }

    private Set<Long> favSet(Long userId, List<Long> postIds) {
        if (userId == null || postIds.isEmpty()) {
            return Set.of();
        }
        List<ForumFavorite> favs = favoriteMapper.selectList(Wrappers.<ForumFavorite>lambdaQuery()
                .eq(ForumFavorite::getUserId, userId)
                .in(ForumFavorite::getPostId, postIds));
        return favs.stream().map(ForumFavorite::getPostId).collect(Collectors.toSet());
    }

    private Map<Long, String> companyNames(java.util.Collection<ForumPost> posts) {
        Set<Long> ids = posts.stream().map(ForumPost::getCompanyId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        return companyNameMap(ids);
    }

    private String companyNameOf(Long companyId) {
        if (companyId == null) {
            return null;
        }
        List<Company> list = companyService.findBatch(Set.of(companyId));
        return list.isEmpty() ? null : list.get(0).getName();
    }

    private Map<Long, String> companyNameMap(Set<Long> ids) {
        Map<Long, String> out = new HashMap<>();
        if (ids.isEmpty()) {
            return out;
        }
        List<Company> companies = companyService.findBatch(ids);
        for (Company c : companies) {
            out.put(c.getId(), c.getName());
        }
        return out;
    }

    private PostVO toVO(ForumPost post, String companyName, String authorNickname, boolean favorited) {
        PostVO vo = new PostVO();
        vo.setId(post.getId());
        vo.setCompanyId(post.getCompanyId());
        vo.setCompanyName(companyName);
        vo.setJobTitle(post.getJobTitle());
        vo.setTag(post.getTag());
        vo.setTitle(post.getTitle());
        vo.setProvince(post.getProvince());
        vo.setCity(post.getCity());
        vo.setClaimType(post.getClaimType());
        vo.setAuthorId(post.getUserId());
        vo.setAuthorNickname(authorNickname == null ? nicknameOf(post.getUserId()) : authorNickname);
        vo.setLikeCount(post.getLikeCount());
        vo.setCommentCount(post.getCommentCount());
        vo.setFavorited(favorited);
        vo.setStatus(post.getStatus());
        vo.setAuditReason(post.getAuditReason());
        vo.setCreatedAt(post.getCreatedAt());
        return vo;
    }

    private Map<Long, String> nicknames(List<Long> userIds) {
        Map<Long, String> out = new HashMap<>();
        if (userIds.isEmpty()) {
            return out;
        }
        List<User> users = userMapper.selectBatchIds(userIds.stream().distinct().toList());
        for (User u : users) {
            out.put(u.getId(), nicknameOf(u));
        }
        return out;
    }

    private String nicknameOf(Long userId) {
        if (userId == null) {
            return "匿名";
        }
        User u = userMapper.selectById(userId);
        return nicknameOf(u);
    }

    private String nicknameOf(User u) {
        if (u == null) {
            return "已注销用户";
        }
        return StringUtils.isBlank(u.getNickname()) ? "用户" + u.getId() : u.getNickname();
    }

    /** 命中词前后各 40 字做纯文本片段（前端负责高亮与转义）。 */
    private String snippetOf(ForumPost post, String keyword) {
        String hay = post.getContent() == null ? "" : post.getContent().replace('\n', ' ');
        String title = post.getTitle() == null ? "" : post.getTitle();
        int idx = title.indexOf(keyword);
        String origin = title;
        if (idx < 0) {
            idx = hay.indexOf(keyword);
            origin = hay;
        }
        if (idx < 0) {
            return hay.length() > 80 ? hay.substring(0, 80) + "…" : hay;
        }
        int start = Math.max(0, idx - 40);
        int end = Math.min(origin.length(), idx + keyword.length() + 40);
        return (start > 0 ? "…" : "") + origin.substring(start, end) + (end < origin.length() ? "…" : "");
    }

    private List<String> normalizeCities(List<String> cities) {
        if (cities == null || cities.isEmpty()) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (String entry : cities) {
            // 兼容 ?cities=北京,上海 与 ?cities=北京&cities=上海 两种传参
            for (String part : entry.split(",")) {
                if (part == null || part.isBlank()) {
                    continue;
                }
                String city = cityCatalog.normalize(part.trim());
                cityCatalog.requireValid(city);
                if (!out.contains(city)) {
                    out.add(city);
                }
            }
        }
        return out;
    }

    private void normalizePage(int page, int size) {
        if (page < 1 || size < 1 || size > 100) {
            throw BizException.param("分页参数非法");
        }
    }

    /** LIKE 转义：保留结果可在 SQL order-by 表达式内安全拼接。 */
    private String escapeLike(String w) {
        return w.replace("\\", "\\\\")
                .replace("'", "''")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    private String trimToNull(String s) {
        return s == null ? null : (s.trim().isEmpty() ? null : s.trim());
    }
}