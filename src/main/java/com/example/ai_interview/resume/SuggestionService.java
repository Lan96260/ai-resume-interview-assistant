package com.example.ai_interview.resume;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ai_interview.common.BizException;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 优化建议处置（A4 验收）：采纳 / 拒绝 / 修改，状态落库，采纳率可统计。
 */
@Service
public class SuggestionService {

    private final ResumeService resumeService;
    private final ResumeSuggestionMapper suggestionMapper;

    public SuggestionService(ResumeService resumeService, ResumeSuggestionMapper suggestionMapper) {
        this.resumeService = resumeService;
        this.suggestionMapper = suggestionMapper;
    }

    /**
     * 处置一条建议：accepted | rejected | edited。
     * 仅允许对 pending 状态建议操作；edited 必须携带 editedText。
     */
    public void dispose(Long suggestionId, SuggestionDisposeRequest req) {
        ResumeSuggestion sg = requireOwnedSuggestion(suggestionId);
        if (!"pending".equals(sg.getStatus())) {
            throw BizException.param("该建议已处置，当前状态: " + sg.getStatus());
        }
        if ("edited".equals(req.getStatus()) && (req.getEditedText() == null || req.getEditedText().isBlank())) {
            throw BizException.param("修改建议必须提供 editedText");
        }
        sg.setStatus(req.getStatus());
        sg.setEditedText(req.getEditedText());
        suggestionMapper.updateById(sg);
    }

    /**
     * 某简历的建议列表（含类型）。采纳率 = accepted / 总建议数，由前端或管理端统计。
     */
    public List<ResumeSuggestion> listByResume(Long resumeId) {
        resumeService.requireOwned(resumeId);
        return suggestionMapper.selectList(
                Wrappers.<ResumeSuggestion>lambdaQuery()
                        .eq(ResumeSuggestion::getResumeId, resumeId)
                        .orderByAsc(ResumeSuggestion::getId));
    }

    private ResumeSuggestion requireOwnedSuggestion(Long suggestionId) {
        ResumeSuggestion sg = suggestionMapper.selectById(suggestionId);
        if (sg == null) {
            throw BizException.param("建议不存在: " + suggestionId);
        }
        Resume resume = resumeService.requireOwned(sg.getResumeId());
        return sg;
    }
}