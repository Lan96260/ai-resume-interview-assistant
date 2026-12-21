package com.example.ai_interview.market;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ai_interview.auth.User;
import com.example.ai_interview.auth.UserMapper;
import com.example.ai_interview.auth.UserVO;
import com.example.ai_interview.common.BizException;
import com.example.ai_interview.common.UserContext;
import com.example.ai_interview.forum.PageResult;
import com.example.ai_interview.resume.Resume;
import com.example.ai_interview.resume.ResumeMapper;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 求职市场核心服务（求职者侧）：
 * 岗位浏览/搜索/详情、收藏、关注企业、投递、我的投递/收藏/关注、求职者资料。
 */
@Service
public class MarketService {

    private final MarketJobMapper jobMapper;
    private final MarketFavoriteMapper favoriteMapper;
    private final MarketFollowMapper followMapper;
    private final MarketApplyMapper applyMapper;
    private final MarketConversationMapper conversationMapper;
    private final MarketUserBlacklistMapper blacklistMapper;
    private final MarketCompanyBlacklistMapper companyBlacklistMapper;
    private final MarketJobReportMapper jobReportMapper;
    private final UserMapper userMapper;
    private final ResumeMapper resumeMapper;
    private final ObjectMapper objectMapper;

    /** 上传根目录（与简历上传共用）：头像实际存于 {root}/avatar/，通过 /files/ 静态映射访问。 */
    @Value("${app.upload.dir:./uploads}")
    private String uploaderRoot;

    public MarketService(MarketJobMapper jobMapper,
                         MarketFavoriteMapper favoriteMapper,
                         MarketFollowMapper followMapper,
                         MarketApplyMapper applyMapper,
                         MarketConversationMapper conversationMapper,
                         MarketUserBlacklistMapper blacklistMapper,
                         MarketCompanyBlacklistMapper companyBlacklistMapper,
                         MarketJobReportMapper jobReportMapper,
                         UserMapper userMapper,
                         ResumeMapper resumeMapper,
                         ObjectMapper objectMapper) {
        this.jobMapper = jobMapper;
        this.favoriteMapper = favoriteMapper;
        this.followMapper = followMapper;
        this.applyMapper = applyMapper;
        this.conversationMapper = conversationMapper;
        this.blacklistMapper = blacklistMapper;
        this.companyBlacklistMapper = companyBlacklistMapper;
        this.jobReportMapper = jobReportMapper;
        this.userMapper = userMapper;
        this.resumeMapper = resumeMapper;
        this.objectMapper = objectMapper;
    }

    // ---------- 分类 ----------

    /** 返回全部分类及在招数量（发布状态统计），未发布不计数。 */
    public List<CategoryVO> categories() {
        List<MarketJob> jobs = jobMapper.selectList(
                Wrappers.<MarketJob>lambdaQuery().eq(MarketJob::getStatus, MarketConstants.JOB_PUBLISHED));
        java.util.Map<String, Long> byCat = jobs.stream()
                .filter(j -> j.getCategory() != null && !j.getCategory().isBlank())
                .collect(Collectors.groupingBy(MarketJob::getCategory, Collectors.counting()));
        return MarketConstants.CATEGORIES.stream()
                .map(c -> new CategoryVO(c, byCat.getOrDefault(c, 0L)))
                .collect(Collectors.toList());
    }

    // ---------- 岗位浏览 ----------

    /**
     * 岗位列表/搜索：仅 published；支持分类/工作类型/城市/关键词（标题与岗位描述 LIKE）；
     * 已拉黑企业的岗位不对该求职者展示；登录时附带 favorited/followed/applied 标志。
     */
    public PageResult<JobVO> listJobs(String category, String workType, String city,
                                      String keyword, int page, int size) {
        page = Math.max(1, page);
        size = Math.min(50, Math.max(1, size));
        String cat = category == null ? null : category.trim();
        if (cat != null && !cat.isEmpty() && !MarketConstants.CATEGORIES.contains(cat)) {
            throw BizException.param("无效的岗位分类：" + cat);
        }
        String wt = workType == null ? null : workType.trim();
        if (wt != null && !wt.isEmpty() && !MarketConstants.WORK_TYPES.contains(wt)) {
            throw BizException.param("无效的兼职类型：" + wt);
        }
        String cityFilter = city == null ? null : city.trim();
        String kw = keyword == null ? null : keyword.trim();
        if (kw != null && kw.length() > 50) {
            throw BizException.param("搜索关键词最多 50 字");
        }
        Long uid = UserContext.getUserId();
        var wrapper = Wrappers.<MarketJob>lambdaQuery()
                .eq(MarketJob::getStatus, MarketConstants.JOB_PUBLISHED)
                .eq(cat != null && !cat.isEmpty(), MarketJob::getCategory, cat)
                .eq(wt != null && !wt.isEmpty(), MarketJob::getWorkType, wt)
                .eq(cityFilter != null && !cityFilter.isEmpty(), MarketJob::getCity, cityFilter)
                .and(kw != null && !kw.isEmpty(), w -> w
                        .like(MarketJob::getTitle, kw).or()
                        .like(MarketJob::getDescription, kw))
                .orderByDesc(MarketJob::getPublishedAt)
                .orderByDesc(MarketJob::getId);
        // 求职者拉黑的企业岗位不可见（SQL 层排除并分页）
        Set<Long> blackCompanyIds = blackCompanyIds(uid);
        if (!blackCompanyIds.isEmpty()) {
            wrapper.notIn(MarketJob::getCompanyId, blackCompanyIds);
        }
        Page<MarketJob> p = jobMapper.selectPage(new Page<>(page, size), wrapper);
        List<JobVO> records = p.getRecords().stream()
                .map(j -> toVO(j, uid))
                .collect(Collectors.toList());
        return new PageResult<>(records, p.getTotal(), page, size);
    }

    /** 岗位详情：浏览量 +1，返回带完整信息与登录标志的 VO。 */
    @Transactional
    public JobVO jobDetail(Long id) {
        MarketJob job = jobMapper.selectById(id);
        if (job == null) {
            throw BizException.param("岗位不存在");
        }
        Long uid = UserContext.getUserId();
        // 非在招岗位（草稿/被驳回/已下架）仅本企业可查看，避免公开接口泄露未发布岗位
        boolean owner = uid != null && uid.equals(job.getCompanyId());
        if (!MarketConstants.JOB_PUBLISHED.equals(job.getStatus()) && !owner) {
            throw BizException.param("岗位不存在或已下架");
        }
        // 浏览量仅对在招岗位累计
        if (MarketConstants.JOB_PUBLISHED.equals(job.getStatus())) {
            job.setViewCount((job.getViewCount() == null ? 0 : job.getViewCount()) + 1);
            jobMapper.updateById(job);
        }
        return toVO(job, uid);
    }

    /** 企业公开主页：企业信息 + 在招岗位。 */
    public java.util.Map<String, Object> companyPage(Long companyId) {
        User company = userMapper.selectById(companyId);
        if (company == null || !"company".equals(company.getRole())) {
            throw BizException.param("企业不存在");
        }
        CompanyVO vo = new CompanyVO();
        vo.setId(company.getId());
        vo.setCompanyName(company.getCompanyName() == null ? company.getNickname() : company.getCompanyName());
        vo.setIndustry(company.getIndustry());
        vo.setCompanyDesc(company.getCompanyDesc());
        vo.setAvatarColor(company.getAvatarColor() == null ? "accent" : company.getAvatarColor());
        vo.setLogoText(logoText(company));
        vo.setIndustryList(company.getIndustryList());
        vo.setAuditStatus(company.getAuditStatus() == null ? "none" : company.getAuditStatus());
        vo.setActiveJobCount(jobMapper.selectCount(Wrappers.<MarketJob>lambdaQuery()
                .eq(MarketJob::getCompanyId, companyId)
                .eq(MarketJob::getStatus, MarketConstants.JOB_PUBLISHED)));
        vo.setFollowerCount(followMapper.selectCount(Wrappers.<MarketFollow>lambdaQuery()
                .eq(MarketFollow::getCompanyId, companyId)));
        Long uid = UserContext.getUserId();
        if (uid != null) {
            vo.setFollowed(followMapper.selectCount(Wrappers.<MarketFollow>lambdaQuery()
                    .eq(MarketFollow::getUserId, uid)
                    .eq(MarketFollow::getCompanyId, companyId)) > 0);
            vo.setBlacklisted(blacklistMapper.selectCount(Wrappers.<MarketUserBlacklist>lambdaQuery()
                    .eq(MarketUserBlacklist::getStudentId, uid)
                    .eq(MarketUserBlacklist::getCompanyId, companyId)) > 0);
        }
        List<JobVO> jobs = jobMapper.selectList(Wrappers.<MarketJob>lambdaQuery()
                        .eq(MarketJob::getCompanyId, companyId)
                        .eq(MarketJob::getStatus, MarketConstants.JOB_PUBLISHED)
                        .orderByDesc(MarketJob::getPublishedAt))
                .stream().map(j -> toVO(j, uid)).collect(Collectors.toList());
        return java.util.Map.of("company", vo, "jobs", jobs);
    }

    // ---------- 收藏 ----------

    /** 收藏/取消收藏岗位（幂等，重复调用即切换）。返回当前是否已收藏。 */
    @Transactional
    public boolean toggleFavorite(Long jobId) {
        Long uid = requireLogin();
        MarketJob job = jobMapper.selectById(jobId);
        if (job == null) {
            throw BizException.param("岗位不存在");
        }
        MarketFavorite exist = favoriteMapper.selectOne(Wrappers.<MarketFavorite>lambdaQuery()
                .eq(MarketFavorite::getUserId, uid)
                .eq(MarketFavorite::getJobId, jobId));
        if (exist != null) {
            favoriteMapper.deleteById(exist.getId());
            job.setFavoriteCount(Math.max(0, (job.getFavoriteCount() == null ? 0 : job.getFavoriteCount()) - 1));
            jobMapper.updateById(job);
            return false;
        }
        MarketFavorite f = new MarketFavorite();
        f.setUserId(uid);
        f.setJobId(jobId);
        f.setCreatedAt(LocalDateTime.now());
        favoriteMapper.insert(f);
        job.setFavoriteCount((job.getFavoriteCount() == null ? 0 : job.getFavoriteCount()) + 1);
        jobMapper.updateById(job);
        return true;
    }

    /** 我的岗位收藏：支持分类与关键词（岗位标题/描述/公司名）过滤。 */
    public PageResult<JobVO> myFavorites(int page, int size, String category, String keyword) {
        Long uid = requireLogin();
        page = Math.max(1, page);
        size = Math.min(50, Math.max(1, size));
        if (category != null && !MarketConstants.CATEGORIES.contains(category)) {
            throw BizException.param("无效的岗位分类：" + category);
        }
        String kw = keyword == null ? null : keyword.trim();
        if (kw != null && (kw.length() > 50)) {
            throw BizException.param("搜索关键词最多 50 字");
        }
        QueryWrapper<MarketFavorite> wrapper = Wrappers.query();
        wrapper.eq("user_id", uid);
        if (category != null && !category.isEmpty()) {
            wrapper.apply("EXISTS (SELECT 1 FROM market_job j WHERE j.id = market_job_favorite.job_id AND j.category = {0})", category);
        }
        if (kw != null && !kw.isEmpty()) {
            String like = escapeLike(kw);
            wrapper.apply("EXISTS (SELECT 1 FROM market_job j WHERE j.id = market_job_favorite.job_id"
                    + " AND (j.title LIKE {0} OR j.description LIKE {0} OR j.company_name LIKE {0}))", "%" + like + "%");
        }
        wrapper.orderByDesc("created_at");
        Page<MarketFavorite> p = favoriteMapper.selectPage(new Page<>(page, size), wrapper);
        List<Long> jobIds = p.getRecords().stream().map(MarketFavorite::getJobId).toList();
        List<JobVO> records = jobIds.isEmpty() ? Collections.emptyList()
                : jobMapper.selectBatchIds(jobIds).stream().map(j -> toVO(j, uid)).collect(Collectors.toList());
        return new PageResult<>(records, p.getTotal(), page, size);
    }

    // ---------- 头像上传 / 面试岗位源 ----------

    /** 上传头像：仅图片类型，保存到 uploads/avatar/，更新用户 avatar_url，返回最新用户信息。 */
    @Transactional
    public UserVO uploadAvatar(MultipartFile file) {
        Long uid = requireLogin();
        if (file == null || file.isEmpty()) {
            throw BizException.param("请选择要上传的头像图片");
        }
        String ctype = file.getContentType() == null ? "" : file.getContentType().toLowerCase();
        boolean okType = ctype.startsWith("image/");
        String ext = extensionOf(file.getOriginalFilename());
        if (!okType || !Set.of("jpg", "jpeg", "png", "gif", "webp").contains(ext)) {
            throw BizException.param("仅支持 jpg/jpeg/png/gif/webp 图片");
        }
        if (file.getSize() > 5 * 1024 * 1024) {
            throw BizException.param("头像图片不能超过 5MB");
        }
        try {
            Path root = Paths.get(uploaderRoot).toAbsolutePath().normalize().resolve("avatar");
            Files.createDirectories(root);
            String name = UUID.randomUUID().toString().replace("-", "") + "." + ext;
            Path target = root.resolve(name).normalize();
            if (!target.startsWith(root)) {
                throw BizException.param("非法的文件路径");
            }
            file.transferTo(target);
            User user = userMapper.selectById(uid);
            if (user == null) {
                throw BizException.unauthorized("用户不存在");
            }
            String newUrl = "/files/avatar/" + name;
            String oldUrl = user.getAvatarUrl();
            user.setAvatarUrl(newUrl);
            userMapper.updateById(user);
            // 清理旧头像文件（忽略失败）
            if (oldUrl != null && oldUrl.startsWith("/files/avatar/")) {
                try {
                    Files.deleteIfExists(root.resolve(oldUrl.substring("/files/avatar/".length())));
                } catch (Exception ignored) {
                }
            }
            return UserVO.from(user);
        } catch (IOException e) {
            throw new BizException(500, "头像上传失败：" + e.getMessage());
        }
    }

    /**
     * 模拟面试可用岗位源：我的收藏 + 我的投递里的岗位（去重，按收藏时间与投递时间混合倒序）。
     */
    public List<JobVO> myInterviewJobs() {
        Long uid = requireLogin();
        List<Long> jobIds = new ArrayList<>();
        // 收藏优先展示（最近收藏在前）
        List<MarketFavorite> favs = favoriteMapper.selectList(Wrappers.<MarketFavorite>lambdaQuery()
                .eq(MarketFavorite::getUserId, uid)
                .orderByDesc(MarketFavorite::getCreatedAt));
        List<MarketApply> applies = applyMapper.selectList(Wrappers.<MarketApply>lambdaQuery()
                .eq(MarketApply::getUserId, uid)
                .orderByDesc(MarketApply::getApplyAt));
        Set<Long> seen = new LinkedHashSet<>();
        for (MarketApply a : applies) {
            seen.add(a.getJobId());
        }
        for (MarketFavorite f : favs) {
            if (seen.add(f.getJobId())) {
                jobIds.add(f.getJobId());
            }
        }
        for (MarketApply a : applies) {
            if (seen.contains(a.getJobId()) && !jobIds.contains(a.getJobId())) {
                jobIds.add(a.getJobId());
            }
        }
        if (jobIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<MarketJob> jobs = jobMapper.selectBatchIds(jobIds);
        java.util.Map<Long, MarketJob> byId = new java.util.HashMap<>();
        for (MarketJob j : jobs) {
            byId.put(j.getId(), j);
        }
        List<JobVO> result = new ArrayList<>();
        for (Long id : jobIds) {
            MarketJob j = byId.get(id);
            if (j != null) {
                result.add(toVO(j, uid));
            }
        }
        return result;
    }

    /** 校验所选岗位均在当前用户的收藏/投递中，返回对应岗位实体列表。 */
    public List<MarketJob> verifyAndCollectMyJobs(List<Long> jobIds) {
        Long uid = requireLogin();
        if (jobIds == null || jobIds.isEmpty()) {
            throw BizException.param("请至少选择一个岗位 JD");
        }
        List<Long> ids = jobIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            throw BizException.param("请至少选择一个岗位 JD");
        }
        if (ids.size() > 3) {
            throw BizException.param("一次最多选择 3 个岗位一起汇总 JD");
        }
        Set<Long> mine = new LinkedHashSet<>();
        favoriteMapper.selectList(Wrappers.<MarketFavorite>lambdaQuery()
                        .eq(MarketFavorite::getUserId, uid)
                        .in(MarketFavorite::getJobId, ids))
                .forEach(f -> mine.add(f.getJobId()));
        applyMapper.selectList(Wrappers.<MarketApply>lambdaQuery()
                        .eq(MarketApply::getUserId, uid)
                        .in(MarketApply::getJobId, ids))
                .forEach(a -> mine.add(a.getJobId()));
        List<Long> valid = ids.stream().filter(mine::contains).toList();
        if (valid.isEmpty()) {
            throw BizException.param("所选岗位不在你的收藏或投递记录中，请先收藏或投递后再用于模拟面试");
        }
        return jobMapper.selectBatchIds(valid);
    }

    private String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private String extensionOf(String name) {
        if (name == null) return "";
        int idx = name.lastIndexOf('.');
        return idx < 0 ? "" : name.substring(idx + 1).toLowerCase();
    }

    // ---------- 关注企业 ----------

    /** 关注/取消关注企业（幂等切换），返回当前是否已关注。 */
    @Transactional
    public boolean toggleFollow(Long companyId) {
        Long uid = requireLogin();
        User company = userMapper.selectById(companyId);
        if (company == null || !"company".equals(company.getRole())) {
            throw BizException.param("企业不存在");
        }
        MarketFollow exist = followMapper.selectOne(Wrappers.<MarketFollow>lambdaQuery()
                .eq(MarketFollow::getUserId, uid)
                .eq(MarketFollow::getCompanyId, companyId));
        if (exist != null) {
            followMapper.deleteById(exist.getId());
            return false;
        }
        MarketFollow f = new MarketFollow();
        f.setUserId(uid);
        f.setCompanyId(companyId);
        f.setCreatedAt(LocalDateTime.now());
        followMapper.insert(f);
        return true;
    }

    /** 我关注的企业列表（附带在招数与是否已关注标志）。 */
    public PageResult<CompanyVO> myFollows(int page, int size) {
        Long uid = requireLogin();
        page = Math.max(1, page);
        size = Math.min(50, Math.max(1, size));
        Page<MarketFollow> p = followMapper.selectPage(new Page<>(page, size),
                Wrappers.<MarketFollow>lambdaQuery().eq(MarketFollow::getUserId, uid)
                        .orderByDesc(MarketFollow::getCreatedAt));
        List<Long> ids = p.getRecords().stream().map(MarketFollow::getCompanyId).toList();
        List<CompanyVO> records = ids.isEmpty() ? Collections.emptyList() : ids.stream()
                .map(id -> companyPage(id))
                .map(m -> (CompanyVO) m.get("company"))
                .collect(Collectors.toList());
        return new PageResult<>(records, p.getTotal(), page, size);
    }

    // ---------- 拉黑企业 ----------

    /** 求职者拉黑/取消拉黑企业：拉黑后不再接收该企业的岗位与消息。返回当前是否已拉黑。 */
    @Transactional
    public boolean toggleBlacklist(Long companyId) {
        Long uid = requireLogin();
        User company = userMapper.selectById(companyId);
        if (company == null || !"company".equals(company.getRole())) {
            throw BizException.param("企业不存在");
        }
        if (Objects.equals(companyId, uid)) {
            throw BizException.param("不能拉黑自己");
        }
        MarketUserBlacklist exist = blacklistMapper.selectOne(Wrappers.<MarketUserBlacklist>lambdaQuery()
                .eq(MarketUserBlacklist::getStudentId, uid)
                .eq(MarketUserBlacklist::getCompanyId, companyId));
        if (exist != null) {
            blacklistMapper.deleteById(exist.getId());
            return false;
        }
        // 拉黑后也清除与企业的会话（不再显示与接收该企业消息）
        MarketConversation conv = conversationMapper.selectOne(Wrappers.<MarketConversation>lambdaQuery()
                .eq(MarketConversation::getStudentId, uid)
                .eq(MarketConversation::getCompanyId, companyId));
        if (conv != null) {
            conversationMapper.deleteById(conv.getId());
        }
        MarketUserBlacklist b = new MarketUserBlacklist();
        b.setStudentId(uid);
        b.setCompanyId(companyId);
        b.setCreatedAt(LocalDateTime.now());
        try {
            blacklistMapper.insert(b);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            return true;
        }
        return true;
    }

    /** 我拉黑的企业列表。 */
    public PageResult<CompanyVO> myBlacklist(int page, int size) {
        Long uid = requireLogin();
        page = Math.max(1, page);
        size = Math.min(50, Math.max(1, size));
        Page<MarketUserBlacklist> p = blacklistMapper.selectPage(new Page<>(page, size),
                Wrappers.<MarketUserBlacklist>lambdaQuery().eq(MarketUserBlacklist::getStudentId, uid)
                        .orderByDesc(MarketUserBlacklist::getCreatedAt));
        List<Long> ids = p.getRecords().stream().map(MarketUserBlacklist::getCompanyId).toList();
        List<CompanyVO> records = ids.isEmpty() ? Collections.emptyList() : ids.stream()
                .map(id -> companyPage(id))
                .map(m -> (CompanyVO) m.get("company"))
                .collect(Collectors.toList());
        return new PageResult<>(records, p.getTotal(), page, size);
    }

    /** 当前求职者是否已拉黑某企业。 */
    public boolean isBlacklisted(Long companyId) {
        Long uid = requireLogin();
        return blacklistMapper.selectCount(Wrappers.<MarketUserBlacklist>lambdaQuery()
                .eq(MarketUserBlacklist::getStudentId, uid)
                .eq(MarketUserBlacklist::getCompanyId, companyId)) > 0;
    }

    private Set<Long> blackCompanyIds(Long uid) {
        if (uid == null) {
            return Collections.emptySet();
        }
        return blacklistMapper.selectList(Wrappers.<MarketUserBlacklist>lambdaQuery()
                        .eq(MarketUserBlacklist::getStudentId, uid))
                .stream().map(MarketUserBlacklist::getCompanyId).collect(Collectors.toSet());
    }

    // ---------- 岗位举报 ----------

    /** 求职者举报岗位：同一用户对同一岗位最多一条待处理举报。 */
    @Transactional
    public long reportJob(Long jobId, String reason, String detail) {
        Long uid = requireLogin();
        User me = userMapper.selectById(uid);
        if (me == null || "admin".equals(me.getRole())) {
            throw BizException.forbidden("无权举报");
        }
        MarketJob job = jobMapper.selectById(jobId);
        if (job == null) {
            throw BizException.param("岗位不存在");
        }
        MarketJobReport exist = jobReportMapper.selectOne(Wrappers.<MarketJobReport>lambdaQuery()
                .eq(MarketJobReport::getJobId, jobId)
                .eq(MarketJobReport::getReporterId, uid)
                .eq(MarketJobReport::getStatus, MarketConstants.REPORT_PENDING));
        if (exist != null) {
            throw BizException.param("你已举报该岗位，处理中请勿重复提交");
        }
        MarketJobReport r = new MarketJobReport();
        r.setJobId(jobId);
        r.setJobTitle(job.getTitle());
        r.setCompanyId(job.getCompanyId());
        r.setCompanyName(job.getCompanyName());
        r.setReporterId(uid);
        r.setReporterName(me.getNickname());
        r.setReason(reason);
        r.setDetail(detail);
        r.setStatus(MarketConstants.REPORT_PENDING);
        r.setCreatedAt(LocalDateTime.now());
        jobReportMapper.insert(r);
        return r.getId();
    }

    // ---------- 投递 ----------

    /** 校验所选简历归属当前用户，返回简历实体；resumeId 为空时返回 null。 */
    private Resume requireOwnResume(Long resumeId) {
        if (resumeId == null) {
            return null;
        }
        Resume resume = resumeMapper.selectById(resumeId);
        if (resume == null) {
            throw BizException.param("简历不存在，请重新选择");
        }
        if (!Objects.equals(resume.getUserId(), UserContext.getUserId())) {
            throw BizException.forbidden("无权使用该简历");
        }
        return resume;
    }

    /** 投递岗位：仅 published；一人一岗一条（uk 兜底）；同时创建与企业的一对一会话。
     *  与 AIjianLi 一致：投递即默认建立会话。
     *  已投递但被拒绝（rejected）时可使用新简历重新投递（复用原记录，更新状态与简历）。 */
    @Transactional
    public ApplyVO apply(ApplyRequest req) {
        Long uid = requireLogin();
        if (req.getJobId() == null) {
            throw BizException.param("请选择岗位");
        }
        if (req.getResumeId() == null) {
            throw BizException.param("请选择用于投递的简历");
        }
        Resume resume = requireOwnResume(req.getResumeId());
        if (resume == null) {
            throw BizException.param("请选择用于投递的简历");
        }
        MarketJob job = requirePublished(req.getJobId());
        if (Objects.equals(job.getCompanyId(), uid)) {
            throw BizException.param("不能投递自己发布的岗位");
        }
        // 企业拉黑求职者：拉黑期间禁止投递该企业岗位；移出黑名单后恢复正常投递
        if (companyBlacklistMapper.selectCount(Wrappers.<MarketCompanyBlacklist>lambdaQuery()
                .eq(MarketCompanyBlacklist::getCompanyId, job.getCompanyId())
                .eq(MarketCompanyBlacklist::getStudentId, uid)) > 0) {
            throw BizException.param("你已被该企业拉黑，暂无法投递该岗位");
        }
        MarketApply exist = applyMapper.selectOne(Wrappers.<MarketApply>lambdaQuery()
                .eq(MarketApply::getUserId, uid)
                .eq(MarketApply::getJobId, job.getId()));
        if (exist != null) {
            // 被拒绝或已撤回的记录允许重新投递：复用原记录，状态回到「待查看」，更新简历与投递时间
            if (MarketConstants.APPLY_REJECTED.equals(exist.getStatus())
                    || MarketConstants.APPLY_WITHDRAWN.equals(exist.getStatus())) {
                checkProfileComplete(uid);
                exist.setResumeId(resume.getId());
                // 冗余投递时简历快照：即使求职者之后删除简历，企业端仍可查看投递时的简历
                exist.setResumeFileName(resume.getFileName());
                exist.setResumeRawText(resume.getRawText());
                exist.setApplyCount(exist.getApplyCount() == null ? 2 : exist.getApplyCount() + 1);
                exist.setStatus(MarketConstants.APPLY_SUBMITTED);
                exist.setApplyAt(LocalDateTime.now());
                exist.setLastUpdateAt(LocalDateTime.now());
                exist.setNote(null);
                applyMapper.updateById(exist);
                // 岗位投递数仅在首次投递时累计，重新投递不重复计数
                ensureConversation(uid, job.getCompanyId(), job.getId());
                return toApplyVO(exist);
            }
            return toApplyVO(exist);
        }
        checkProfileComplete(uid);

        MarketApply apply = new MarketApply();
        apply.setUserId(uid);
        apply.setJobId(job.getId());
        apply.setResumeId(resume.getId());
        // 冗余投递时简历快照：即使求职者之后删除简历，企业端仍可查看投递时的简历
        apply.setResumeFileName(resume.getFileName());
        apply.setResumeRawText(resume.getRawText());
        apply.setApplyCount(1);
        apply.setJobTitle(job.getTitle());
        apply.setCompanyId(job.getCompanyId());
        apply.setCompanyName(job.getCompanyName());
        apply.setLogoText(job.getLogoText());
        apply.setLogoColor(job.getLogoColor());
        apply.setSalaryText(job.getSalaryText());
        apply.setWorkType(job.getWorkType());
        apply.setCity(job.getCity());
        apply.setCategory(job.getCategory());
        apply.setStatus(MarketConstants.APPLY_SUBMITTED);
        apply.setApplyAt(LocalDateTime.now());
        apply.setLastUpdateAt(LocalDateTime.now());
        try {
            applyMapper.insert(apply);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            return toApplyVO(applyMapper.selectOne(Wrappers.<MarketApply>lambdaQuery()
                    .eq(MarketApply::getUserId, uid)
                    .eq(MarketApply::getJobId, job.getId())));
        }

        // 岗位投递数 +1；创建/更新会话
        job.setApplyCount((job.getApplyCount() == null ? 0 : job.getApplyCount()) + 1);
        jobMapper.updateById(job);
        ensureConversation(uid, job.getCompanyId(), job.getId());
        return toApplyVO(apply);
    }

    private void checkProfileComplete(Long uid) {
        // 校验求职者资料完整性（学校/专业/电话）
        User student = userMapper.selectById(uid);
        if (student == null) {
            throw BizException.unauthorized("用户不存在");
        }
        if (isBlank(student.getSchool()) || isBlank(student.getMajor()) || isBlank(student.getPhone())) {
            throw BizException.param("请先完善个人资料（学校/专业/联系电话）再投递");
        }
    }

    /** 我的投递：可按状态筛选（submitted/viewed/interview_invited/hired/rejected/withdrawn）。 */
    public PageResult<ApplyVO> myApplies(String status, int page, int size) {
        Long uid = requireLogin();
        page = Math.max(1, page);
        size = Math.min(50, Math.max(1, size));
        Page<MarketApply> p = applyMapper.selectPage(new Page<>(page, size),
                Wrappers.<MarketApply>lambdaQuery()
                        .eq(MarketApply::getUserId, uid)
                        .eq(status != null && !status.isBlank(), MarketApply::getStatus, status)
                        .orderByDesc(MarketApply::getApplyAt));
        List<ApplyVO> records = p.getRecords().stream().map(this::toApplyVO).collect(Collectors.toList());
        return new PageResult<>(records, p.getTotal(), page, size);
    }

    /** 学生撤回投递：仅 submitted/viewed 可撤回。 */
    @Transactional
    public ApplyVO withdraw(Long applyId) {
        Long uid = requireLogin();
        MarketApply apply = applyMapper.selectById(applyId);
        if (apply == null || !Objects.equals(apply.getUserId(), uid)) {
            throw BizException.param("投递记录不存在");
        }
        if (MarketConstants.APPLY_WITHDRAWN.equals(apply.getStatus())
                || MarketConstants.APPLY_HIRED.equals(apply.getStatus())) {
            throw BizException.param("该投递当前状态不可撤回");
        }
        apply.setStatus(MarketConstants.APPLY_WITHDRAWN);
        apply.setLastUpdateAt(LocalDateTime.now());
        applyMapper.updateById(apply);
        return toApplyVO(apply);
    }

    // ---------- 求职者资料 ----------

    /** 查看当前求职者资料（学校/专业/电话/头像色）。 */
    public User profile() {
        Long uid = requireLogin();
        return userMapper.selectById(uid);
    }

    /** 更新求职者资料。 */
    public UserVO updateProfile(ProfileUpdateRequest req) {
        Long uid = requireLogin();
        User user = userMapper.selectById(uid);
        if (req.getSchool() != null) {
            user.setSchool(req.getSchool().trim());
        }
        if (req.getMajor() != null) {
            user.setMajor(req.getMajor().trim());
        }
        if (req.getPhone() != null) {
            user.setPhone(req.getPhone().trim());
        }
        if (req.getNickname() != null && !req.getNickname().isBlank()) {
            user.setNickname(req.getNickname().trim());
        }
        if (req.getAvatarColor() != null) {
            user.setAvatarColor(req.getAvatarColor());
        }
        userMapper.updateById(user);
        return UserVO.from(user);
    }

    // ---------- 内部工具 ----------

    /** 查询/幂等创建会话（求职者与企业一对一会话，uk(student_id,company_id)）。 */
    private MarketConversation ensureConversation(Long studentId, Long companyId, Long jobId) {
        MarketConversation conv = conversationMapper.selectOne(Wrappers.<MarketConversation>lambdaQuery()
                .eq(MarketConversation::getStudentId, studentId)
                .eq(MarketConversation::getCompanyId, companyId));
        if (conv != null) {
            if (conv.getJobId() == null && jobId != null) {
                conv.setJobId(jobId);
                conversationMapper.updateById(conv);
            }
            return conv;
        }
        conv = new MarketConversation();
        conv.setStudentId(studentId);
        conv.setCompanyId(companyId);
        conv.setJobId(jobId);
        conv.setUnreadStudent(0);
        conv.setUnreadCompany(0);
        conv.setUpdatedAt(LocalDateTime.now());
        conv.setCreatedAt(LocalDateTime.now());
        try {
            conversationMapper.insert(conv);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            return conversationMapper.selectOne(Wrappers.<MarketConversation>lambdaQuery()
                    .eq(MarketConversation::getStudentId, studentId)
                    .eq(MarketConversation::getCompanyId, companyId));
        }
        return conv;
    }

    /** 获取在招岗位，否则抛业务异常。 */
    public MarketJob requirePublished(Long jobId) {
        MarketJob job = jobMapper.selectById(jobId);
        if (job == null) {
            throw BizException.param("岗位不存在");
        }
        if (!MarketConstants.JOB_PUBLISHED.equals(job.getStatus())) {
            throw BizException.param("岗位未在招聘中");
        }
        return job;
    }

    /** 实体转 VO：tags/requirements JSON 字符串解析为列表，附带登录用户的相关标志。 */
    private JobVO toVO(MarketJob j, Long uid) {
        JobVO vo = new JobVO();
        vo.setId(j.getId());
        vo.setCompanyId(j.getCompanyId());
        vo.setCompanyName(j.getCompanyName());
        vo.setLogoText(j.getLogoText());
        vo.setLogoColor(j.getLogoColor());
        vo.setTitle(j.getTitle());
        vo.setWorkType(j.getWorkType());
        vo.setCategory(j.getCategory());
        vo.setSalaryMin(j.getSalaryMin());
        vo.setSalaryMax(j.getSalaryMax());
        vo.setPayUnit(j.getPayUnit());
        vo.setSalaryText(j.getSalaryText());
        vo.setCity(j.getCity());
        vo.setDistrict(j.getDistrict());
        vo.setLocationText(j.getLocationText());
        vo.setTags(parseJsonList(j.getTags()));
        vo.setRequirements(parseJsonList(j.getRequirements()));
        vo.setDescription(j.getDescription());
        vo.setHiringCount(j.getHiringCount());
        vo.setStatus(j.getStatus());
        vo.setAuditReason(j.getAuditReason());
        vo.setApplyCount(j.getApplyCount());
        vo.setFavoriteCount(j.getFavoriteCount());
        vo.setViewCount(j.getViewCount());
        vo.setPublishedAt(j.getPublishedAt());
        vo.setCreatedAt(j.getCreatedAt());
        if (uid != null) {
            vo.setFavorited(favoriteMapper.selectCount(Wrappers.<MarketFavorite>lambdaQuery()
                    .eq(MarketFavorite::getUserId, uid)
                    .eq(MarketFavorite::getJobId, j.getId())) > 0);
            vo.setFollowed(followMapper.selectCount(Wrappers.<MarketFollow>lambdaQuery()
                    .eq(MarketFollow::getUserId, uid)
                    .eq(MarketFollow::getCompanyId, j.getCompanyId())) > 0);
            // rejected（被拒）状态不算已投递，允许重新投递
            MarketApply myApply = applyMapper.selectOne(Wrappers.<MarketApply>lambdaQuery()
                    .eq(MarketApply::getUserId, uid)
                    .eq(MarketApply::getJobId, j.getId()));
            if (myApply != null) {
                vo.setAppliedStatus(myApply.getStatus());
                // rejected（被拒）/ withdrawn（已撤回）均不算已投递，允许再次投递
                vo.setApplied(!MarketConstants.APPLY_REJECTED.equals(myApply.getStatus())
                        && !MarketConstants.APPLY_WITHDRAWN.equals(myApply.getStatus()));
            }
        }
        return vo;
    }

    /** 投递记录转 VO（含学生资料），并附带投递时选择的简历信息。 */
    private ApplyVO toApplyVO(MarketApply a) {
        ApplyVO vo = new ApplyVO();
        vo.setId(a.getId());
        vo.setUserId(a.getUserId());
        vo.setJobId(a.getJobId());
        vo.setJobTitle(a.getJobTitle());
        vo.setCompanyId(a.getCompanyId());
        vo.setCompanyName(a.getCompanyName());
        vo.setLogoText(a.getLogoText());
        vo.setLogoColor(a.getLogoColor());
        vo.setSalaryText(a.getSalaryText());
        vo.setWorkType(a.getWorkType());
        vo.setCity(a.getCity());
        vo.setCategory(a.getCategory());
        vo.setStatus(a.getStatus());
        vo.setApplyAt(a.getApplyAt());
        vo.setLastUpdateAt(a.getLastUpdateAt());
        vo.setNote(a.getNote());
        vo.setResumeId(a.getResumeId());
        vo.setApplyCount(a.getApplyCount());
        String fn = a.getResumeFileName();
        String raw = a.getResumeRawText();
        if (fn == null && raw == null) {
            // 旧数据兼容：投递时未冗余快照的记录，回退实时读取 resume 表
            if (a.getResumeId() != null) {
                Resume resume = resumeMapper.selectById(a.getResumeId());
                if (resume != null) {
                    fn = resume.getFileName();
                    raw = resume.getRawText();
                }
            }
        }
        vo.setResumeFileName(fn);
        vo.setResumeRawText(raw);
        User student = userMapper.selectById(a.getUserId());
        if (student != null) {
            vo.setStudentName(student.getNickname());
            vo.setSchool(student.getSchool());
            vo.setMajor(student.getMajor());
            vo.setPhone(student.getPhone());
        }
        return vo;
    }

    /** 解析 JSON 数组字符串为 List<String>，解析失败返回空列表。 */
    private List<String> parseJsonList(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private Long requireLogin() {
        Long uid = UserContext.getUserId();
        if (uid == null) {
            throw BizException.unauthorized("请先登录");
        }
        return uid;
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private String logoText(User u) {
        String name = u.getCompanyName() == null ? u.getNickname() : u.getCompanyName();
        if (name == null || name.isBlank()) {
            return "企";
        }
        return name.substring(0, 1);
    }

    /** 薪资格式化：120-150元/天。 */
    public static String salaryText(BigDecimal min, BigDecimal max, String payUnit) {
        if (min == null && max == null) {
            return "面议";
        }
        String unit = payUnit == null ? "/天" : payUnit;
        if (min != null && max != null && !min.equals(max)) {
            return min.stripTrailingZeros().toPlainString() + "-" + max.stripTrailingZeros().toPlainString() + "元" + unit;
        }
        BigDecimal v = min != null ? min : max;
        return v.stripTrailingZeros().toPlainString() + "元" + unit;
    }
}