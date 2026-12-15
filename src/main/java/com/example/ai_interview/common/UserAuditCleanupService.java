package com.example.ai_interview.common;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ai_interview.admin.SiteVisitLog;
import com.example.ai_interview.admin.SiteVisitLogMapper;
import com.example.ai_interview.forum.ForumComment;
import com.example.ai_interview.forum.ForumCommentMapper;
import com.example.ai_interview.forum.ForumFavorite;
import com.example.ai_interview.forum.ForumFavoriteMapper;
import com.example.ai_interview.forum.ForumPost;
import com.example.ai_interview.forum.ForumPostMapper;
import com.example.ai_interview.forum.ForumReport;
import com.example.ai_interview.forum.ForumReportMapper;
import com.example.ai_interview.forum.UserCityFollow;
import com.example.ai_interview.forum.UserCityFollowMapper;
import com.example.ai_interview.interview.InterviewAnswer;
import com.example.ai_interview.interview.InterviewAnswerMapper;
import com.example.ai_interview.interview.InterviewQuestion;
import com.example.ai_interview.interview.InterviewQuestionMapper;
import com.example.ai_interview.interview.InterviewSession;
import com.example.ai_interview.interview.InterviewSessionMapper;
import com.example.ai_interview.jd.CapabilityGap;
import com.example.ai_interview.jd.CapabilityGapMapper;
import com.example.ai_interview.jd.JobJd;
import com.example.ai_interview.jd.JobJdMapper;
import com.example.ai_interview.market.MarketApply;
import com.example.ai_interview.market.MarketApplyMapper;
import com.example.ai_interview.market.MarketCandidateFavorite;
import com.example.ai_interview.market.MarketCandidateFavoriteMapper;
import com.example.ai_interview.market.MarketChatMessage;
import com.example.ai_interview.market.MarketChatMessageMapper;
import com.example.ai_interview.market.MarketCompanyBlacklist;
import com.example.ai_interview.market.MarketCompanyBlacklistMapper;
import com.example.ai_interview.market.MarketConversation;
import com.example.ai_interview.market.MarketConversationMapper;
import com.example.ai_interview.market.MarketFavorite;
import com.example.ai_interview.market.MarketFavoriteMapper;
import com.example.ai_interview.market.MarketFollow;
import com.example.ai_interview.market.MarketFollowMapper;
import com.example.ai_interview.market.MarketJob;
import com.example.ai_interview.market.MarketJobAudit;
import com.example.ai_interview.market.MarketJobAuditMapper;
import com.example.ai_interview.market.MarketJobMapper;
import com.example.ai_interview.market.MarketJobReport;
import com.example.ai_interview.market.MarketJobReportMapper;
import com.example.ai_interview.market.MarketOfficialConversation;
import com.example.ai_interview.market.MarketOfficialConversationMapper;
import com.example.ai_interview.market.MarketOfficialMessage;
import com.example.ai_interview.market.MarketOfficialMessageMapper;
import com.example.ai_interview.market.MarketSystemMessage;
import com.example.ai_interview.market.MarketSystemMessageMapper;
import com.example.ai_interview.market.MarketUserBlacklist;
import com.example.ai_interview.market.MarketUserBlacklistMapper;
import com.example.ai_interview.matchhistory.MatchHistory;
import com.example.ai_interview.matchhistory.MatchHistoryMapper;
import com.example.ai_interview.resume.HallucinationLog;
import com.example.ai_interview.resume.HallucinationLogMapper;
import com.example.ai_interview.resume.Resume;
import com.example.ai_interview.resume.ResumeEvent;
import com.example.ai_interview.resume.ResumeEventMapper;
import com.example.ai_interview.resume.ResumeMapper;
import com.example.ai_interview.resume.ResumeSuggestion;
import com.example.ai_interview.resume.ResumeSuggestionMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 用户删除/注销时的全量级联清理：删除该用户在全部业务表中产生或关联的数据，
 * 使系统管理员与其他用户不再看到该用户发出的任何信息。
 * 所有业务表均无外键约束，按子表先删、父表后删的依赖顺序执行，保证不产生悬空引用。
 */
@Service
public class UserAuditCleanupService {

    private final MarketJobAuditMapper jobAuditMapper;
    private final MarketJobMapper jobMapper;
    private final MarketApplyMapper applyMapper;
    private final MarketFavoriteMapper jobFavoriteMapper;
    private final MarketFollowMapper followMapper;
    private final MarketJobReportMapper jobReportMapper;
    private final MarketConversationMapper conversationMapper;
    private final MarketChatMessageMapper chatMessageMapper;
    private final MarketCandidateFavoriteMapper candidateFavoriteMapper;
    private final MarketUserBlacklistMapper userBlacklistMapper;
    private final MarketCompanyBlacklistMapper companyBlacklistMapper;
    private final MarketSystemMessageMapper systemMessageMapper;
    private final MarketOfficialConversationMapper officialConversationMapper;
    private final MarketOfficialMessageMapper officialMessageMapper;
    private final ForumPostMapper postMapper;
    private final ForumCommentMapper commentMapper;
    private final ForumFavoriteMapper forumFavoriteMapper;
    private final ForumReportMapper forumReportMapper;
    private final UserCityFollowMapper cityFollowMapper;
    private final SiteVisitLogMapper siteVisitLogMapper;
    private final ResumeMapper resumeMapper;
    private final ResumeEventMapper resumeEventMapper;
    private final ResumeSuggestionMapper resumeSuggestionMapper;
    private final HallucinationLogMapper hallucinationLogMapper;
    private final JobJdMapper jobJdMapper;
    private final CapabilityGapMapper capabilityGapMapper;
    private final InterviewSessionMapper interviewSessionMapper;
    private final InterviewQuestionMapper interviewQuestionMapper;
    private final InterviewAnswerMapper interviewAnswerMapper;
    private final MatchHistoryMapper matchHistoryMapper;

    public UserAuditCleanupService(MarketJobAuditMapper jobAuditMapper,
                                   MarketJobMapper jobMapper,
                                   MarketApplyMapper applyMapper,
                                   MarketFavoriteMapper jobFavoriteMapper,
                                   MarketFollowMapper followMapper,
                                   MarketJobReportMapper jobReportMapper,
                                   MarketConversationMapper conversationMapper,
                                   MarketChatMessageMapper chatMessageMapper,
                                   MarketCandidateFavoriteMapper candidateFavoriteMapper,
                                   MarketUserBlacklistMapper userBlacklistMapper,
                                   MarketCompanyBlacklistMapper companyBlacklistMapper,
                                   MarketSystemMessageMapper systemMessageMapper,
                                   MarketOfficialConversationMapper officialConversationMapper,
                                   MarketOfficialMessageMapper officialMessageMapper,
                                   ForumPostMapper postMapper,
                                   ForumCommentMapper commentMapper,
                                   ForumFavoriteMapper forumFavoriteMapper,
                                   ForumReportMapper forumReportMapper,
                                   UserCityFollowMapper cityFollowMapper,
                                   SiteVisitLogMapper siteVisitLogMapper,
                                   ResumeMapper resumeMapper,
                                   ResumeEventMapper resumeEventMapper,
                                   ResumeSuggestionMapper resumeSuggestionMapper,
                                   HallucinationLogMapper hallucinationLogMapper,
                                   JobJdMapper jobJdMapper,
                                   CapabilityGapMapper capabilityGapMapper,
                                   InterviewSessionMapper interviewSessionMapper,
                                   InterviewQuestionMapper interviewQuestionMapper,
                                   InterviewAnswerMapper interviewAnswerMapper,
                                   MatchHistoryMapper matchHistoryMapper) {
        this.jobAuditMapper = jobAuditMapper;
        this.jobMapper = jobMapper;
        this.applyMapper = applyMapper;
        this.jobFavoriteMapper = jobFavoriteMapper;
        this.followMapper = followMapper;
        this.jobReportMapper = jobReportMapper;
        this.conversationMapper = conversationMapper;
        this.chatMessageMapper = chatMessageMapper;
        this.candidateFavoriteMapper = candidateFavoriteMapper;
        this.userBlacklistMapper = userBlacklistMapper;
        this.companyBlacklistMapper = companyBlacklistMapper;
        this.systemMessageMapper = systemMessageMapper;
        this.officialConversationMapper = officialConversationMapper;
        this.officialMessageMapper = officialMessageMapper;
        this.postMapper = postMapper;
        this.commentMapper = commentMapper;
        this.forumFavoriteMapper = forumFavoriteMapper;
        this.forumReportMapper = forumReportMapper;
        this.cityFollowMapper = cityFollowMapper;
        this.siteVisitLogMapper = siteVisitLogMapper;
        this.resumeMapper = resumeMapper;
        this.resumeEventMapper = resumeEventMapper;
        this.resumeSuggestionMapper = resumeSuggestionMapper;
        this.hallucinationLogMapper = hallucinationLogMapper;
        this.jobJdMapper = jobJdMapper;
        this.capabilityGapMapper = capabilityGapMapper;
        this.interviewSessionMapper = interviewSessionMapper;
        this.interviewQuestionMapper = interviewQuestionMapper;
        this.interviewAnswerMapper = interviewAnswerMapper;
        this.matchHistoryMapper = matchHistoryMapper;
    }

    private static <T> List<Long> collect(List<T> rows, Function<T, Long> idExtractor) {
        return rows.stream().map(idExtractor).collect(Collectors.toList());
    }

    /**
     * 全量级联清理某用户在全部业务表中产生或关联的数据（管理员删除/用户注销/重复注册复用旧账号时调用）。
     */
    @Transactional
    public void cleanupAllByUser(Long userId) {
        cleanupMarketData(userId);
        cleanupForumData(userId);
        cleanupResumeJdInterviewData(userId);
        cleanupMiscData(userId);
    }

    /** 求职市场模块：岗位、投递、收藏、关注、会话、消息、拉黑、举报、系统消息、官方会话。 */
    private void cleanupMarketData(Long userId) {
        List<Long> jobIds = collect(jobMapper.selectList(Wrappers.<MarketJob>lambdaQuery()
                .eq(MarketJob::getCompanyId, userId)), MarketJob::getId);

        List<Long> conversationIds = collect(conversationMapper.selectList(Wrappers.<MarketConversation>lambdaQuery()
                .eq(MarketConversation::getStudentId, userId)
                .or()
                .eq(MarketConversation::getCompanyId, userId)), MarketConversation::getId);
        if (!conversationIds.isEmpty()) {
            chatMessageMapper.delete(Wrappers.<MarketChatMessage>lambdaQuery()
                    .in(MarketChatMessage::getConversationId, conversationIds));
            conversationMapper.deleteBatchIds(conversationIds);
        }

        applyMapper.delete(Wrappers.<MarketApply>lambdaQuery()
                .eq(MarketApply::getUserId, userId));
        applyMapper.delete(Wrappers.<MarketApply>lambdaQuery()
                .eq(MarketApply::getCompanyId, userId));
        if (!jobIds.isEmpty()) {
            applyMapper.delete(Wrappers.<MarketApply>lambdaQuery()
                    .in(MarketApply::getJobId, jobIds));
        }

        jobFavoriteMapper.delete(Wrappers.<MarketFavorite>lambdaQuery()
                .eq(MarketFavorite::getUserId, userId));
        if (!jobIds.isEmpty()) {
            jobFavoriteMapper.delete(Wrappers.<MarketFavorite>lambdaQuery()
                    .in(MarketFavorite::getJobId, jobIds));
        }

        followMapper.delete(Wrappers.<MarketFollow>lambdaQuery()
                .eq(MarketFollow::getUserId, userId));
        followMapper.delete(Wrappers.<MarketFollow>lambdaQuery()
                .eq(MarketFollow::getCompanyId, userId));

        jobReportMapper.delete(Wrappers.<MarketJobReport>lambdaQuery()
                .eq(MarketJobReport::getReporterId, userId));
        jobReportMapper.delete(Wrappers.<MarketJobReport>lambdaQuery()
                .eq(MarketJobReport::getCompanyId, userId));
        if (!jobIds.isEmpty()) {
            jobReportMapper.delete(Wrappers.<MarketJobReport>lambdaQuery()
                    .in(MarketJobReport::getJobId, jobIds));
        }

        candidateFavoriteMapper.delete(Wrappers.<MarketCandidateFavorite>lambdaQuery()
                .eq(MarketCandidateFavorite::getCompanyId, userId));
        candidateFavoriteMapper.delete(Wrappers.<MarketCandidateFavorite>lambdaQuery()
                .eq(MarketCandidateFavorite::getStudentId, userId));

        userBlacklistMapper.delete(Wrappers.<MarketUserBlacklist>lambdaQuery()
                .eq(MarketUserBlacklist::getStudentId, userId));
        userBlacklistMapper.delete(Wrappers.<MarketUserBlacklist>lambdaQuery()
                .eq(MarketUserBlacklist::getCompanyId, userId));

        companyBlacklistMapper.delete(Wrappers.<MarketCompanyBlacklist>lambdaQuery()
                .eq(MarketCompanyBlacklist::getCompanyId, userId));
        companyBlacklistMapper.delete(Wrappers.<MarketCompanyBlacklist>lambdaQuery()
                .eq(MarketCompanyBlacklist::getStudentId, userId));

        systemMessageMapper.delete(Wrappers.<MarketSystemMessage>lambdaQuery()
                .eq(MarketSystemMessage::getUserId, userId));

        List<Long> officialIds = collect(officialConversationMapper.selectList(Wrappers.<MarketOfficialConversation>lambdaQuery()
                .eq(MarketOfficialConversation::getUserId, userId)), MarketOfficialConversation::getId);
        if (!officialIds.isEmpty()) {
            officialMessageMapper.delete(Wrappers.<MarketOfficialMessage>lambdaQuery()
                    .in(MarketOfficialMessage::getConversationId, officialIds));
            officialConversationMapper.deleteBatchIds(officialIds);
        }

        jobAuditMapper.delete(Wrappers.<MarketJobAudit>lambdaQuery()
                .eq(MarketJobAudit::getCompanyId, userId));

        if (!jobIds.isEmpty()) {
            jobMapper.deleteBatchIds(jobIds);
        }
    }

    /** 讨论区模块：帖子、评论、收藏、举报、关注城市。 */
    private void cleanupForumData(Long userId) {
        List<Long> postIds = collect(postMapper.selectList(Wrappers.<ForumPost>lambdaQuery()
                .eq(ForumPost::getUserId, userId)), ForumPost::getId);

        Set<Long> commentIds = new LinkedHashSet<>(collect(commentMapper.selectList(Wrappers.<ForumComment>lambdaQuery()
                .eq(ForumComment::getUserId, userId)), ForumComment::getId));

        if (!postIds.isEmpty()) {
            commentIds.addAll(collect(commentMapper.selectList(Wrappers.<ForumComment>lambdaQuery()
                    .in(ForumComment::getPostId, postIds)), ForumComment::getId));

            forumReportMapper.delete(Wrappers.<ForumReport>lambdaQuery()
                    .eq(ForumReport::getTargetType, "post")
                    .in(ForumReport::getTargetId, postIds));
        }

        if (!commentIds.isEmpty()) {
            forumReportMapper.delete(Wrappers.<ForumReport>lambdaQuery()
                    .eq(ForumReport::getTargetType, "comment")
                    .in(ForumReport::getTargetId, commentIds));
            commentMapper.deleteBatchIds(commentIds);
        }

        forumReportMapper.delete(Wrappers.<ForumReport>lambdaQuery()
                .eq(ForumReport::getReporterId, userId));

        if (!postIds.isEmpty()) {
            forumFavoriteMapper.delete(Wrappers.<ForumFavorite>lambdaQuery()
                    .in(ForumFavorite::getPostId, postIds));
            postMapper.deleteBatchIds(postIds);
        }

        forumFavoriteMapper.delete(Wrappers.<ForumFavorite>lambdaQuery()
                .eq(ForumFavorite::getUserId, userId));

        cityFollowMapper.delete(Wrappers.<UserCityFollow>lambdaQuery()
                .eq(UserCityFollow::getUserId, userId));
    }

    /** 简历/JD/面试/匹配：简历链（事件、建议、幻觉日志、能力缺口）、JD 链、面试链、匹配历史。 */
    private void cleanupResumeJdInterviewData(Long userId) {
        List<Long> resumeIds = collect(resumeMapper.selectList(Wrappers.<Resume>lambdaQuery()
                .eq(Resume::getUserId, userId)), Resume::getId);
        if (!resumeIds.isEmpty()) {
            resumeSuggestionMapper.delete(Wrappers.<ResumeSuggestion>lambdaQuery()
                    .in(ResumeSuggestion::getResumeId, resumeIds));
            resumeEventMapper.delete(Wrappers.<ResumeEvent>lambdaQuery()
                    .in(ResumeEvent::getResumeId, resumeIds));
            hallucinationLogMapper.delete(Wrappers.<HallucinationLog>lambdaQuery()
                    .in(HallucinationLog::getResumeId, resumeIds));
            capabilityGapMapper.delete(Wrappers.<CapabilityGap>lambdaQuery()
                    .in(CapabilityGap::getResumeId, resumeIds));
            resumeMapper.deleteBatchIds(resumeIds);
        }

        List<Long> jdIds = collect(jobJdMapper.selectList(Wrappers.<JobJd>lambdaQuery()
                .eq(JobJd::getUserId, userId)), JobJd::getId);
        if (!jdIds.isEmpty()) {
            capabilityGapMapper.delete(Wrappers.<CapabilityGap>lambdaQuery()
                    .in(CapabilityGap::getJdId, jdIds));
            jobJdMapper.deleteBatchIds(jdIds);
        }

        List<Long> sessionIds = collect(interviewSessionMapper.selectList(Wrappers.<InterviewSession>lambdaQuery()
                .eq(InterviewSession::getUserId, userId)), InterviewSession::getId);
        if (!sessionIds.isEmpty()) {
            List<Long> questionIds = collect(interviewQuestionMapper.selectList(Wrappers.<InterviewQuestion>lambdaQuery()
                    .in(InterviewQuestion::getSessionId, sessionIds)), InterviewQuestion::getId);
            if (!questionIds.isEmpty()) {
                interviewAnswerMapper.delete(Wrappers.<InterviewAnswer>lambdaQuery()
                        .in(InterviewAnswer::getQuestionId, questionIds));
                interviewQuestionMapper.deleteBatchIds(questionIds);
            }
            interviewSessionMapper.deleteBatchIds(sessionIds);
        }

        matchHistoryMapper.delete(Wrappers.<MatchHistory>lambdaQuery()
                .eq(MatchHistory::getUserId, userId));
    }

    /** 使用记录：访问日志。 */
    private void cleanupMiscData(Long userId) {
        siteVisitLogMapper.delete(Wrappers.<SiteVisitLog>lambdaQuery()
                .eq(SiteVisitLog::getUserId, userId));
    }
}