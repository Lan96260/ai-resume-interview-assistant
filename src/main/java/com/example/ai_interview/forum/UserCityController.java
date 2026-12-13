package com.example.ai_interview.forum;

import com.example.ai_interview.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 用户点：关注城市 / 收藏列表（M5 13.3 / 13.9 节）。
 * GET 关注城市为可选登录（未登录返回空数组）；其余强制登录。
 */
@RestController
@RequestMapping("/api/user")
public class UserCityController {

    private final ForumService forumService;

    public UserCityController(ForumService forumService) {
        this.forumService = forumService;
    }

    /** 我关注的城市（未登录返回空数组）。 */
    @GetMapping("/cities")
    public Result<List<CityFollowVO>> myCities() {
        return Result.ok(forumService.listMyCities());
    }

    /** 整体替换关注城市（最多 5 个，全部须在白名单内）。 */
    @PutMapping("/cities")
    public Result<List<CityFollowVO>> updateCities(@RequestBody List<String> cities) {
        return Result.ok(forumService.replaceMyCities(cities));
    }

    /** 我的收藏（支持分类 avoid/interview/ask 与关键词搜索；帖子已删除时 status=deleted 占位展示）。 */
    @GetMapping("/favorites")
    public Result<PageResult<FavoriteVO>> favorites(@RequestParam(defaultValue = "1") int page,
                                                    @RequestParam(defaultValue = "10") int size,
                                                    @RequestParam(required = false) String tag,
                                                    @RequestParam(required = false) String keyword) {
        return Result.ok(forumService.listFavorites(page, size, tag, keyword));
    }
}