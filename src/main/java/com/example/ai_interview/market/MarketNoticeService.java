package com.example.ai_interview.market;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ai_interview.auth.User;
import com.example.ai_interview.auth.UserMapper;
import com.example.ai_interview.common.BizException;
import com.example.ai_interview.common.UserContext;
import com.example.ai_interview.forum.PageResult;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 系统消息与官方会话：
 * - 新注册用户（求职者/企业）默认下发一条欢迎系统消息；
 * - 对所有存量用户一次性广播（app_broadcast_record 防重复）；
 * - 管理员与用户（求职者/企业）之间的"官方会话"，用户在视角上带"官方"标识与普通会话区分。
 */
@Service
public class MarketNoticeService {

    public static final String WELCOME_BROADCAST_KEY = "welcome_broadcast_v1";

    private final MarketSystemMessageMapper systemMessageMapper;
    private final MarketOfficialConversationMapper officialConversationMapper;
    private final MarketOfficialMessageMapper officialMessageMapper;
    private final AppBroadcastRecordMapper broadcastRecordMapper;
    private final UserMapper userMapper;

    public MarketNoticeService(MarketSystemMessageMapper systemMessageMapper,
                               MarketOfficialConversationMapper officialConversationMapper,
                               MarketOfficialMessageMapper officialMessageMapper,
                               AppBroadcastRecordMapper broadcastRecordMapper,
                               UserMapper userMapper) {
        this.systemMessageMapper = systemMessageMapper;
        this.officialConversationMapper = officialConversationMapper;
        this.officialMessageMapper = officialMessageMapper;
        this.broadcastRecordMapper = broadcastRecordMapper;
        this.userMapper = userMapper;
    }

    public static String welcomeText(String role) {
        if ("company".equals(role)) {
            return "欢迎入驻 AI 面试助手企业端！请完善企业资料（含行业多选、营业执照），保存后将由系统管理员审核，审核通过后即可发布岗位招聘。";
        }
        return "欢迎使用 AI 面试助手！你可以浏览岗位市场、投递简历、收藏岗位，或进入求职论坛参与讨论；完善个人资料后即可投递岗位。";
    }

    /** 为新注册用户（求职者/企业/管理员）下发一条默认系统消息。 */
    @Transactional
    public void welcomeForNewUser(Long userId, String role) {
        MarketSystemMessage msg = new MarketSystemMessage();
        msg.setUserId(userId);
        msg.setContent(welcomeText(role));
        msg.setType("welcome");
        msg.setLinkType("none");
        msg.setRead(false);
        msg.setCreatedAt(LocalDateTime.now());
        systemMessageMapper.insert(msg);
    }

    /** 对所有用户一次性下发欢迎广播（biz_key 防重复；仅执行一次）。 */
    @Transactional
    public synchronized void broadcastWelcomeOnce() {
        AppBroadcastRecord exist = broadcastRecordMapper.selectOne(
                Wrappers.<AppBroadcastRecord>lambdaQuery().eq(AppBroadcastRecord::getBizKey, WELCOME_BROADCAST_KEY));
        if (exist != null) {
            return;
        }
        List<User> users = userMapper.selectList(Wrappers.<User>lambdaQuery());
        for (User u : users) {
            if (u.getRole() == null || "admin".equals(u.getRole())) {
                continue;
            }
            MarketSystemMessage msg = new MarketSystemMessage();
            msg.setUserId(u.getId());
            msg.setContent("欢迎使用 AI 面试助手！求职市场新增「人才市场 / 企业管理 / 数据看板 / 官方会话」等功能，欢迎体验。");
            msg.setType("broadcast");
            msg.setLinkType("none");
            msg.setRead(false);
            msg.setCreatedAt(LocalDateTime.now());
            systemMessageMapper.insert(msg);
        }
        AppBroadcastRecord rec = new AppBroadcastRecord();
        rec.setBizKey(WELCOME_BROADCAST_KEY);
        rec.setCreatedAt(LocalDateTime.now());
        broadcastRecordMapper.insert(rec);
    }

    // ---------- 我的系统消息 ----------

    /** 我的系统消息列表（分页，倒序）。 */
    public PageResult<SystemMessageVO> mySystemMessages(int page, int size) {
        Long uid = requireLogin();
        page = Math.max(1, page);
        size = Math.min(50, Math.max(1, size));
        Page<MarketSystemMessage> p = systemMessageMapper.selectPage(new Page<>(page, size),
                Wrappers.<MarketSystemMessage>lambdaQuery()
                        .eq(MarketSystemMessage::getUserId, uid)
                        .orderByDesc(MarketSystemMessage::getCreatedAt));
        List<SystemMessageVO> records = p.getRecords().stream()
                .map(m -> {
                    SystemMessageVO vo = new SystemMessageVO();
                    vo.setId(m.getId());
                    vo.setContent(m.getContent());
                    vo.setType(m.getType());
                    vo.setLinkType(m.getLinkType());
                    vo.setLinkId(m.getLinkId());
                    vo.setRead(m.isRead());
                    vo.setCreatedAt(m.getCreatedAt());
                    return vo;
                }).collect(Collectors.toList());
        return new PageResult<>(records, p.getTotal(), page, size);
    }

    /** 系统消息未读数。 */
    public long systemUnread() {
        Long uid = requireLogin();
        return systemMessageMapper.selectCount(Wrappers.<MarketSystemMessage>lambdaQuery()
                .eq(MarketSystemMessage::getUserId, uid)
                .eq(MarketSystemMessage::isRead, false));
    }

    /** 标记全部系统消息已读。 */
    public void markSystemRead() {
        Long uid = requireLogin();
        List<MarketSystemMessage> list = systemMessageMapper.selectList(
                Wrappers.<MarketSystemMessage>lambdaQuery()
                        .eq(MarketSystemMessage::getUserId, uid)
                        .eq(MarketSystemMessage::isRead, false));
        for (MarketSystemMessage m : list) {
            m.setRead(true);
            systemMessageMapper.updateById(m);
        }
    }

    // ---------- 官方会话（管理员 ↔ 用户） ----------

    /** 我的官方会话：用户视角返回与官方的会话；管理员视角返回全部用户官方会话。 */
    public List<OfficialConversationVO> officialConversations() {
        Long uid = requireLogin();
        User me = userMapper.selectById(uid);
        boolean isAdmin = me != null && "admin".equals(me.getRole());
        var wrapper = Wrappers.<MarketOfficialConversation>lambdaQuery()
                .orderByDesc(MarketOfficialConversation::getUpdatedAt);
        if (!isAdmin) {
            wrapper.eq(MarketOfficialConversation::getUserId, uid);
        }
        return officialConversationMapper.selectList(wrapper).stream()
                .map(c -> toOfficialVO(c, isAdmin))
                .collect(Collectors.toList());
    }

    /** 我的官方会话未读数（用户看 unread_user，管理员看 unread_admin 总和）。 */
    public long officialUnread() {
        Long uid = requireLogin();
        User me = userMapper.selectById(uid);
        if (me != null && "admin".equals(me.getRole())) {
            return officialConversationMapper.selectList(Wrappers.<MarketOfficialConversation>lambdaQuery())
                    .stream().mapToLong(MarketOfficialConversation::getUnreadAdmin).sum();
        }
        MarketOfficialConversation conv = officialConversationMapper.selectOne(
                Wrappers.<MarketOfficialConversation>lambdaQuery().eq(MarketOfficialConversation::getUserId, uid));
        return conv == null ? 0 : conv.getUnreadUser();
    }

    /** 用户名下：为当前登录用户创建/获取官方会话并返回会话 id。 */
    public Long ensureSelfOfficialConversation() {
        Long uid = requireLogin();
        return ensureOfficialConversation(uid);
    }

    /** 用户侧：获取/创建与官方的会话（管理员自动建）。返回会话 id。 */
    public Long ensureOfficialConversation(Long userId) {
        MarketOfficialConversation conv = officialConversationMapper.selectOne(
                Wrappers.<MarketOfficialConversation>lambdaQuery().eq(MarketOfficialConversation::getUserId, userId));
        if (conv == null) {
            User user = userMapper.selectById(userId);
            if (user == null) {
                throw BizException.param("用户不存在");
            }
            conv = new MarketOfficialConversation();
            conv.setUserId(userId);
            conv.setUserRole(user.getRole());
            conv.setLastMessage(null);
            conv.setLastSender(null);
            conv.setUnreadUser(0);
            conv.setUnreadAdmin(0);
            conv.setCreatedAt(LocalDateTime.now());
            conv.setUpdatedAt(LocalDateTime.now());
            try {
                officialConversationMapper.insert(conv);
            } catch (org.springframework.dao.DuplicateKeyException e) {
                conv = officialConversationMapper.selectOne(
                        Wrappers.<MarketOfficialConversation>lambdaQuery().eq(MarketOfficialConversation::getUserId, userId));
            }
        }
        return conv.getId();
    }

    /** 打开官方会话消息；用户视角清零 unread_user，管理员视角清零该会话 unread_admin。 */
    public List<OfficialMessageVO> officialMessages(Long conversationId) {
        Long uid = requireLogin();
        User me = userMapper.selectById(uid);
        MarketOfficialConversation conv = officialConversationMapper.selectById(conversationId);
        if (conv == null) {
            throw BizException.param("会话不存在");
        }
        boolean isAdmin = me != null && "admin".equals(me.getRole());
        boolean mine = isAdmin ? true : Objects.equals(conv.getUserId(), uid);
        if (!mine) {
            throw BizException.forbidden("无权查看该会话");
        }
        if (isAdmin) {
            if (conv.getUnreadAdmin() > 0) {
                conv.setUnreadAdmin(0);
                officialConversationMapper.updateById(conv);
            }
        } else {
            if (conv.getUnreadUser() > 0) {
                conv.setUnreadUser(0);
                officialConversationMapper.updateById(conv);
            }
        }
        return officialMessageMapper.selectList(Wrappers.<MarketOfficialMessage>lambdaQuery()
                        .eq(MarketOfficialMessage::getConversationId, conversationId)
                        .orderByAsc(MarketOfficialMessage::getCreatedAt))
                .stream().map(m -> {
                    OfficialMessageVO vo = new OfficialMessageVO();
                    vo.setId(m.getId());
                    vo.setSenderRole(m.getSenderRole());
                    vo.setType(m.getType());
                    vo.setContent(m.getContent());
                    vo.setCreatedAt(m.getCreatedAt());
                    boolean senderIsUser = "user".equals(m.getSenderRole());
                    vo.setMine(isAdmin ? !senderIsUser : senderIsUser);
                    return vo;
                }).collect(Collectors.toList());
    }

    /** 发送官方消息：管理员发给用户，或用户回复管理员。 */
    @Transactional
    public OfficialMessageVO sendOfficial(Long conversationId, String content) {
        Long uid = requireLogin();
        User me = userMapper.selectById(uid);
        if (me == null) {
            throw BizException.unauthorized("用户不存在");
        }
        MarketOfficialConversation conv = officialConversationMapper.selectById(conversationId);
        if (conv == null) {
            throw BizException.param("会话不存在");
        }
        boolean isAdmin = "admin".equals(me.getRole());
        if (!isAdmin && !Objects.equals(conv.getUserId(), uid)) {
            throw BizException.forbidden("无权在该会话发言");
        }
        if (content == null || content.isBlank()) {
            throw BizException.param("消息内容不能为空");
        }
        String senderRole = isAdmin ? "admin" : "user";
        MarketOfficialMessage msg = new MarketOfficialMessage();
        msg.setConversationId(conversationId);
        msg.setSenderRole(senderRole);
        msg.setType("text");
        msg.setContent(content.trim());
        msg.setCreatedAt(LocalDateTime.now());
        officialMessageMapper.insert(msg);

        conv.setLastSender(senderRole);
        conv.setLastMessage(content.trim().length() > 60 ? content.trim().substring(0, 60) : content.trim());
        if ("admin".equals(senderRole)) {
            conv.setUnreadUser(conv.getUnreadUser() + 1);
        } else {
            conv.setUnreadAdmin(conv.getUnreadAdmin() + 1);
        }
        conv.setUpdatedAt(LocalDateTime.now());
        officialConversationMapper.updateById(conv);

        OfficialMessageVO vo = new OfficialMessageVO();
        vo.setId(msg.getId());
        vo.setSenderRole(msg.getSenderRole());
        vo.setType(msg.getType());
        vo.setContent(msg.getContent());
        vo.setCreatedAt(msg.getCreatedAt());
        vo.setMine(true);
        return vo;
    }

    private OfficialConversationVO toOfficialVO(MarketOfficialConversation c, boolean isAdmin) {
        OfficialConversationVO vo = new OfficialConversationVO();
        vo.setId(c.getId());
        vo.setUserId(c.getUserId());
        vo.setUserRole(c.getUserRole());
        vo.setLastMessage(c.getLastMessage());
        vo.setLastSender(c.getLastSender());
        vo.setUnread(isAdmin ? c.getUnreadAdmin() : c.getUnreadUser());
        vo.setUpdatedAt(c.getUpdatedAt());
        User u = userMapper.selectById(c.getUserId());
        if (u != null) {
            vo.setUserName(u.getNickname());
            vo.setCompanyName(u.getCompanyName());
            vo.setAvatarColor(u.getAvatarColor() == null ? "accent" : u.getAvatarColor());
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

    /** 系统消息 VO。 */
    public static class SystemMessageVO {
        private Long id;
        private String content;
        private String type;
        private String linkType;
        private Long linkId;
        private boolean read;
        private LocalDateTime createdAt;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
        public String getLinkType() { return linkType; }
        public void setLinkType(String linkType) { this.linkType = linkType; }
        public Long getLinkId() { return linkId; }
        public void setLinkId(Long linkId) { this.linkId = linkId; }
        public boolean isRead() { return read; }
        public void setRead(boolean read) { this.read = read; }
        public LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    }

    /** 官方会话 VO。 */
    public static class OfficialConversationVO {
        private Long id;
        private Long userId;
        private String userRole;
        private String userName;
        private String companyName;
        private String avatarColor;
        private String lastMessage;
        private String lastSender;
        private Integer unread;
        private LocalDateTime updatedAt;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
        public String getUserRole() { return userRole; }
        public void setUserRole(String userRole) { this.userRole = userRole; }
        public String getUserName() { return userName; }
        public void setUserName(String userName) { this.userName = userName; }
        public String getCompanyName() { return companyName; }
        public void setCompanyName(String companyName) { this.companyName = companyName; }
        public String getAvatarColor() { return avatarColor; }
        public void setAvatarColor(String avatarColor) { this.avatarColor = avatarColor; }
        public String getLastMessage() { return lastMessage; }
        public void setLastMessage(String lastMessage) { this.lastMessage = lastMessage; }
        public String getLastSender() { return lastSender; }
        public void setLastSender(String lastSender) { this.lastSender = lastSender; }
        public Integer getUnread() { return unread; }
        public void setUnread(Integer unread) { this.unread = unread; }
        public LocalDateTime getUpdatedAt() { return updatedAt; }
        public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    }

    /** 官方会话消息 VO。 */
    public static class OfficialMessageVO {
        private Long id;
        private String senderRole;
        private String type;
        private String content;
        private LocalDateTime createdAt;
        private boolean mine;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getSenderRole() { return senderRole; }
        public void setSenderRole(String senderRole) { this.senderRole = senderRole; }
        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
        public LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
        public boolean isMine() { return mine; }
        public void setMine(boolean mine) { this.mine = mine; }
    }
}