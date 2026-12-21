package com.example.ai_interview.market;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ai_interview.auth.User;
import com.example.ai_interview.auth.UserMapper;
import com.example.ai_interview.common.BizException;
import com.example.ai_interview.common.UserContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 求职市场聊天服务：会话列表、消息记录、发送文本/图片/文件、统计未读数。
 */
@Service
public class MarketChatService {

    private final MarketConversationMapper conversationMapper;
    private final MarketChatMessageMapper messageMapper;
    private final MarketJobMapper jobMapper;
    private final UserMapper userMapper;
    private final MarketUserBlacklistMapper blacklistMapper;
    private final MarketFileStorageService fileStorage;

    public MarketChatService(MarketConversationMapper conversationMapper,
                             MarketChatMessageMapper messageMapper,
                             MarketJobMapper jobMapper,
                             UserMapper userMapper,
                             MarketUserBlacklistMapper blacklistMapper,
                             MarketFileStorageService fileStorage) {
        this.conversationMapper = conversationMapper;
        this.messageMapper = messageMapper;
        this.jobMapper = jobMapper;
        this.userMapper = userMapper;
        this.blacklistMapper = blacklistMapper;
        this.fileStorage = fileStorage;
    }

    /**
     * 会话列表：按当前用户视角返回对方信息与未读数。
     * 学生 → 看到与企业的会话（被拉黑企业不显示）；企业 → 看到与学生的会话。
     * 支持 keyword 搜索对方昵称/企业名称，快速定位与谁的聊天。
     */
    public List<ConversationVO> conversations(String keyword) {
        Long uid = requireLogin();
        User me = userMapper.selectById(uid);
        if (me == null) {
            throw BizException.forbidden("用户不存在");
        }
        boolean isCompany = "company".equals(me.getRole());
        String kw = keyword == null ? null : keyword.trim();
        var wrapper = Wrappers.<MarketConversation>lambdaQuery()
                .orderByDesc(MarketConversation::getUpdatedAt);
        if (isCompany) {
            wrapper.eq(MarketConversation::getCompanyId, uid);
        } else {
            wrapper.eq(MarketConversation::getStudentId, uid);
        }
        List<MarketConversation> convs = conversationMapper.selectList(wrapper);

        // 过滤对方账号已不存在的孤儿会话（如账号被清理后残留的空会话，避免列表出现无名称的“会话”）
        Set<Long> counterpartIds = convs.stream()
                .map(c -> isCompany ? c.getStudentId() : c.getCompanyId())
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (!counterpartIds.isEmpty()) {
            Set<Long> existingIds = userMapper.selectList(Wrappers.<User>lambdaQuery()
                            .in(User::getId, counterpartIds)).stream()
                    .map(User::getId)
                    .collect(Collectors.toSet());
            convs = convs.stream()
                    .filter(c -> existingIds.contains(isCompany ? c.getStudentId() : c.getCompanyId()))
                    .collect(Collectors.toList());
        }

        // 求职者视角过滤已被拉黑企业
        if (!isCompany) {
            Set<Long> blackIds = blacklistMapper.selectList(Wrappers.<MarketUserBlacklist>lambdaQuery()
                            .eq(MarketUserBlacklist::getStudentId, uid))
                    .stream().map(MarketUserBlacklist::getCompanyId).collect(Collectors.toSet());
            if (!blackIds.isEmpty()) {
                convs = convs.stream()
                        .filter(c -> !blackIds.contains(c.getCompanyId()))
                        .collect(Collectors.toList());
            }
        }

        List<ConversationVO> list = convs.stream()
                .map(c -> toVO(c, uid, isCompany))
                .filter(vo -> filterByKeyword(vo, kw))
                .collect(Collectors.toList());
        return list;
    }

    private boolean filterByKeyword(ConversationVO vo, String kw) {
        if (kw == null || kw.isEmpty()) {
            return true;
        }
        String target = vo.getStudentName() != null ? vo.getStudentName() : "";
        if (vo.getSchool() != null) {
            target += " " + vo.getSchool();
        }
        if (vo.getMajor() != null) {
            target += " " + vo.getMajor();
        }
        if (vo.getCompanyName() != null) {
            target += " " + vo.getCompanyName();
        }
        if (vo.getJobTitle() != null) {
            target += " " + vo.getJobTitle();
        }
        return target.toLowerCase().contains(kw.toLowerCase());
    }

    /** 当前用户总的未读数（学生看 unread_student，企业看 unread_company）。 */
    public long totalUnread() {
        Long uid = requireLogin();
        User me = userMapper.selectById(uid);
        if (me == null) {
            return 0;
        }
        boolean isCompany = "company".equals(me.getRole());
        var wrapper = Wrappers.<MarketConversation>lambdaQuery();
        if (isCompany) {
            wrapper.eq(MarketConversation::getCompanyId, uid);
            wrapper.apply("unread_company > 0");
        } else {
            wrapper.eq(MarketConversation::getStudentId, uid);
            wrapper.apply("unread_student > 0");
        }
        long n = conversationMapper.selectList(wrapper).size();
        return n;
    }

    /**
     * 打开会话：校验当前用户是会话中的学生或企业，读取消息并清零自己的未读数。
     */
    public List<MessageVO> messages(Long conversationId) {
        Long uid = requireLogin();
        MarketConversation conv = requireMember(conversationId, uid);
        boolean isMyCompany = Objects.equals(conv.getCompanyId(), uid);
        if (isMyCompany) {
            if (conv.getUnreadCompany() != null && conv.getUnreadCompany() > 0) {
                conv.setUnreadCompany(0);
                conversationMapper.updateById(conv);
            }
        } else {
            if (conv.getUnreadStudent() != null && conv.getUnreadStudent() > 0) {
                conv.setUnreadStudent(0);
                conversationMapper.updateById(conv);
            }
        }
        return messageMapper.selectList(Wrappers.<MarketChatMessage>lambdaQuery()
                        .eq(MarketChatMessage::getConversationId, conversationId)
                        .orderByAsc(MarketChatMessage::getCreatedAt))
                .stream().map(m -> toMessageVO(m, uid)).collect(Collectors.toList());
    }

    /** 发送文本/岗位卡片消息。 */
    @Transactional
    public MessageVO send(Long conversationId, String content) {
        Long uid = requireLogin();
        MarketConversation conv = requireMember(conversationId, uid);
        if (content == null || content.isBlank()) {
            throw BizException.param("消息内容不能为空");
        }
        String sender = getSenderRole(uid, conv);
        MarketChatMessage msg = new MarketChatMessage();
        msg.setConversationId(conversationId);
        msg.setSenderRole(sender);
        msg.setType("text");
        msg.setContent(content.trim());
        msg.setCreatedAt(java.time.LocalDateTime.now());
        messageMapper.insert(msg);
        afterSend(conv, sender, content.trim());
        return toMessageVO(msg, uid);
    }

    /** 发送图片或文件。 */
    @Transactional
    public MessageVO upload(Long conversationId, MultipartFile file) {
        Long uid = requireLogin();
        MarketConversation conv = requireMember(conversationId, uid);
        if (file == null || file.isEmpty()) {
            throw BizException.param("请选择文件");
        }
        String sender = getSenderRole(uid, conv);
        MarketFileStorageService.StoredFile sf = fileStorage.save(file);
        boolean image = fileStorage.isImage(file);
        MarketChatMessage msg = new MarketChatMessage();
        msg.setConversationId(conversationId);
        msg.setSenderRole(sender);
        msg.setType(image ? "image" : "file");
        msg.setUrl(sf.getUrl());
        msg.setFileName(sf.getFileName());
        msg.setFileSize(sf.getFileSize());
        msg.setContent(sf.getFileName());
        msg.setCreatedAt(java.time.LocalDateTime.now());
        messageMapper.insert(msg);
        afterSend(conv, sender, "[附件] " + sf.getFileName());
        return toMessageVO(msg, uid);
    }

    /** 发送后更新会话最近消息与对方未读数。 */
    private void afterSend(MarketConversation conv, String sender, String last) {
        if ("company".equals(sender)) {
            conv.setUnreadStudent((conv.getUnreadStudent() == null ? 0 : conv.getUnreadStudent()) + 1);
        } else {
            conv.setUnreadCompany((conv.getUnreadCompany() == null ? 0 : conv.getUnreadCompany()) + 1);
        }
        conv.setLastSender(sender);
        conv.setLastMessage(last.length() > 60 ? last.substring(0, 60) : last);
        conv.setUpdatedAt(java.time.LocalDateTime.now());
        conversationMapper.updateById(conv);
    }

    /**
     * 企业主动邀请求职者：选择本企业发布的岗位，创建/复用会话并发送岗位卡片消息。
     * 求职者收到后可直接点击跳转到对应岗位详情。
     */
    @Transactional
    public MessageVO inviteCandidate(Long studentId, Long jobId) {
        Long companyUserId = requireLogin();
        User me = userMapper.selectById(companyUserId);
        if (me == null || !"company".equals(me.getRole())) {
            throw BizException.forbidden("仅企业账号可邀请求职者");
        }
        User student = userMapper.selectById(studentId);
        if (student == null || !"user".equals(student.getRole())) {
            throw BizException.param("求职者不存在");
        }
        MarketJob job = jobMapper.selectById(jobId);
        if (job == null || !job.getCompanyId().equals(companyUserId)) {
            throw BizException.param("请选择本企业发布的岗位");
        }
        if (!MarketConstants.JOB_PUBLISHED.equals(job.getStatus())) {
            throw BizException.param("该岗位当前不在招聘中，无法发送邀请");
        }

        // 幂等创建/复用会话
        MarketConversation conv = conversationMapper.selectOne(Wrappers.<MarketConversation>lambdaQuery()
                .eq(MarketConversation::getStudentId, studentId)
                .eq(MarketConversation::getCompanyId, companyUserId));
        if (conv == null) {
            conv = new MarketConversation();
            conv.setStudentId(studentId);
            conv.setCompanyId(companyUserId);
            conv.setJobId(jobId);
            conv.setUnreadStudent(0);
            conv.setUnreadCompany(0);
            conv.setCreatedAt(java.time.LocalDateTime.now());
            try {
                conversationMapper.insert(conv);
            } catch (org.springframework.dao.DuplicateKeyException e) {
                conv = conversationMapper.selectOne(Wrappers.<MarketConversation>lambdaQuery()
                        .eq(MarketConversation::getStudentId, studentId)
                        .eq(MarketConversation::getCompanyId, companyUserId));
            }
        } else if (conv.getJobId() == null) {
            conv.setJobId(jobId);
            conversationMapper.updateById(conv);
        }

        String content = "公司向你发出岗位邀请：「" + job.getTitle() + "」，点击岗位卡片查看详情";
        MarketChatMessage msg = new MarketChatMessage();
        msg.setConversationId(conv.getId());
        msg.setSenderRole("company");
        msg.setType("card");
        msg.setContent(content);
        msg.setJobId(job.getId());
        msg.setCreatedAt(java.time.LocalDateTime.now());
        messageMapper.insert(msg);
        afterSend(conv, "company", content);
        return toMessageVO(msg, companyUserId);
    }

    /** 校验当前用户是否为会话成员，返回会话。 */
    private MarketConversation requireMember(Long conversationId, Long uid) {
        MarketConversation conv = conversationMapper.selectById(conversationId);
        if (conv == null) {
            throw BizException.param("会话不存在");
        }
        if (!Objects.equals(conv.getStudentId(), uid) && !Objects.equals(conv.getCompanyId(), uid)) {
            throw BizException.forbidden("无权查看该会话");
        }
        return conv;
    }

    private String getSenderRole(Long uid, MarketConversation conv) {
        return Objects.equals(conv.getCompanyId(), uid) ? "company" : "student";
    }

    private ConversationVO toVO(MarketConversation c, Long uid, boolean isCompany) {
        ConversationVO vo = new ConversationVO();
        vo.setId(c.getId());
        vo.setJobId(c.getJobId());
        vo.setUpdatedAt(c.getUpdatedAt());
        vo.setLastMessage(c.getLastMessage());
        vo.setLastSender(c.getLastSender());
        vo.setUnread(isCompany ? c.getUnreadCompany() : c.getUnreadStudent());
        if (c.getJobId() != null) {
            MarketJob job = jobMapper.selectById(c.getJobId());
            if (job != null) {
                vo.setJobTitle(job.getTitle());
            }
        }
        if (isCompany) {
            // 对面是学生
            User student = userMapper.selectById(c.getStudentId());
            if (student != null) {
                vo.setStudentId(student.getId());
                vo.setStudentName(student.getNickname());
                vo.setSchool(student.getSchool());
                vo.setMajor(student.getMajor());
            }
        } else {
            // 对面是企业
            User company = userMapper.selectById(c.getCompanyId());
            if (company != null) {
                vo.setCompanyId(company.getId());
                vo.setCompanyName(company.getCompanyName() == null ? company.getNickname() : company.getCompanyName());
                vo.setLogoText(logoText(company));
                vo.setLogoColor(company.getAvatarColor() == null ? "accent" : company.getAvatarColor());
            }
        }
        return vo;
    }

    private MessageVO toMessageVO(MarketChatMessage m, Long uid) {
        MessageVO vo = new MessageVO();
        vo.setId(m.getId());
        vo.setSenderRole(m.getSenderRole());
        vo.setType(m.getType());
        vo.setContent(m.getContent());
        vo.setUrl(m.getUrl());
        vo.setFileName(m.getFileName());
        vo.setFileSize(m.getFileSize());
        vo.setJobId(m.getJobId());
        vo.setCreatedAt(m.getCreatedAt());
        MarketConversation conv = conversationMapper.selectById(m.getConversationId());
        if (conv != null) {
            boolean mineByRole = "company".equals(m.getSenderRole())
                    ? Objects.equals(conv.getCompanyId(), uid)
                    : Objects.equals(conv.getStudentId(), uid);
            vo.setMine(mineByRole);
        }
        return vo;
    }

    private Long requireLogin() {
        Long uid = UserContext.getUserId();
        if (uid == null) {
            throw BizException.unauthorized("请先登录");
        }
        return uid;
    }

    private String logoText(User u) {
        String name = u.getCompanyName() == null ? u.getNickname() : u.getCompanyName();
        if (name == null || name.isBlank()) {
            return "企";
        }
        return name.substring(0, 1);
    }
}