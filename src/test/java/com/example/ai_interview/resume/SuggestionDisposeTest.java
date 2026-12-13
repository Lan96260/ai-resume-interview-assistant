package com.example.ai_interview.resume;

import com.example.ai_interview.common.BizException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * M2 A4 验收项：建议状态处置。
 * 采纳 accepted / 拒绝 rejected / 修改 edited(+editedText)；非 pending 不可二次处置。
 */
class SuggestionDisposeTest {

    private ResumeService resumeService;
    private ResumeSuggestionMapper suggestionMapper;
    private SuggestionService service;

    @BeforeEach
    void setUp() {
        resumeService = mock(ResumeService.class);
        suggestionMapper = mock(ResumeSuggestionMapper.class);
        service = new SuggestionService(resumeService, suggestionMapper);
    }

    private Resume ownedResume(Long id) {
        Resume resume = new Resume();
        resume.setId(id);
        resume.setUserId(1L);
        return resume;
    }

    private ResumeSuggestion pendingSuggestion(Long id, Long resumeId) {
        ResumeSuggestion sg = new ResumeSuggestion();
        sg.setId(id);
        sg.setResumeId(resumeId);
        sg.setType("rewrite");
        sg.setStatus("pending");
        return sg;
    }

    @Test
    void acceptSuggestion() {
        when(suggestionMapper.selectById(10L)).thenReturn(pendingSuggestion(10L, 1L));
        when(resumeService.requireOwned(1L)).thenReturn(ownedResume(1L));

        SuggestionDisposeRequest req = new SuggestionDisposeRequest();
        req.setStatus("accepted");
        service.dispose(10L, req);

        verify(suggestionMapper).updateById(any(ResumeSuggestion.class));
    }

    @Test
    void rejectSuggestion() {
        when(suggestionMapper.selectById(11L)).thenReturn(pendingSuggestion(11L, 1L));
        when(resumeService.requireOwned(1L)).thenReturn(ownedResume(1L));

        SuggestionDisposeRequest req = new SuggestionDisposeRequest();
        req.setStatus("rejected");
        service.dispose(11L, req);

        verify(suggestionMapper).updateById(any(ResumeSuggestion.class));
    }

    @Test
    void editRequiresEditedText() {
        when(suggestionMapper.selectById(12L)).thenReturn(pendingSuggestion(12L, 1L));
        when(resumeService.requireOwned(1L)).thenReturn(ownedResume(1L));

        SuggestionDisposeRequest req = new SuggestionDisposeRequest();
        req.setStatus("edited");
        assertThrows(BizException.class, () -> service.dispose(12L, req));
    }

    @Test
    void duplicateDisposeRejected() {
        ResumeSuggestion sg = pendingSuggestion(13L, 1L);
        sg.setStatus("accepted");
        when(suggestionMapper.selectById(13L)).thenReturn(sg);
        when(resumeService.requireOwned(1L)).thenReturn(ownedResume(1L));

        SuggestionDisposeRequest req = new SuggestionDisposeRequest();
        req.setStatus("rejected");
        assertThrows(BizException.class, () -> service.dispose(13L, req));
    }

    @Test
    void suggestionBelongsToOtherUserForbidden() {
        when(suggestionMapper.selectById(14L)).thenReturn(pendingSuggestion(14L, 99L));
        when(resumeService.requireOwned(99L)).thenThrow(BizException.forbidden("无权访问该简历"));

        SuggestionDisposeRequest req = new SuggestionDisposeRequest();
        req.setStatus("accepted");
        assertThrows(BizException.class, () -> service.dispose(14L, req));
    }
}