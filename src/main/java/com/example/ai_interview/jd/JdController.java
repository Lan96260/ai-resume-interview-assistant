package com.example.ai_interview.jd;

import com.example.ai_interview.common.Result;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * JD 与能力匹配接口（文档 5.3 节）：录入 JD、匹配 covered/gap。
 */
@RestController
@RequestMapping("/api")
public class JdController {

    private final JdService jdService;

    public JdController(JdService jdService) {
        this.jdService = jdService;
    }

    /** JD 录入（含公司归一化） */
    @PostMapping("/jd")
    public Result<JobJd> create(@Valid @RequestBody JdCreateRequest req) {
        return Result.ok(jdService.create(req));
    }

    /** JD 列表 */
    @GetMapping("/jd")
    public Result<List<JobJd>> list() {
        return Result.ok(jdService.listMine());
    }

    /** JD 重命名（自定义标题） */
    @PutMapping("/jd/{id}")
    public Result<JobJd> rename(@PathVariable Long id, @Valid @RequestBody JdRenameRequest req) {
        return Result.ok(jdService.rename(id, req.getTitle()));
    }

    /** JD 删除 */
    @DeleteMapping("/jd/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        jdService.delete(id);
        return Result.ok();
    }

    /** 能力匹配（A5 验收） */
    @PostMapping("/match")
    public Result<MatchResultVO> match(@Valid @RequestBody MatchRequest req) {
        return Result.ok(jdService.match(req.getResumeId(), req.getJdId()));
    }
}