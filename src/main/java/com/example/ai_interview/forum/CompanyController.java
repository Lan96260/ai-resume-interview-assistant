package com.example.ai_interview.forum;

import com.example.ai_interview.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 公司接口（M5 13.8 / 13.9 节）：联想搜索、问题聚合摘要。
 * GET 均为可选登录（AuthInterceptor 放行）。
 */
@RestController
@RequestMapping("/api/companies")
public class CompanyController {

    private final CompanyService companyService;

    public CompanyController(CompanyService companyService) {
        this.companyService = companyService;
    }

    /** 公司联想：关键词 ≥2 字，返回前 20 条。 */
    @GetMapping("/search")
    public Result<List<CompanyVO>> search(@RequestParam String keyword) {
        return Result.ok(companyService.search(keyword));
    }

    /** 公司问题聚合摘要（AI summary_v1，增量超 5 条重算）。 */
    @GetMapping("/{companyId}/summary")
    public Result<CompanyVO.SummaryVO> summary(@PathVariable Long companyId) {
        return Result.ok(companyService.getOrGenerateSummary(companyId));
    }
}