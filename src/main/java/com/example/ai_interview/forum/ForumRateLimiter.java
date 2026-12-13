package com.example.ai_interview.forum;

import com.example.ai_interview.common.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/**
 * M5 行为限流（说明书 13.6 节，Redis 计数）：
 * 每日发帖 5 条、每日评论 50 条；搜索 1 秒 1 次 + 每日 200 次。
 * Redis 不可用时降级放行（仅打日志），保证论坛接口不因缓存故障整体不可用。
 */
@Component
public class ForumRateLimiter {

    private static final Logger log = LoggerFactory.getLogger(ForumRateLimiter.class);

    private final StringRedisTemplate redisTemplate;

    public ForumRateLimiter(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /** 计数型限制：key 形如 forum:post:daily:123:2024-06-01，超限抛参数异常。 */
    public void checkDaily(Long userId, String action, int limit, String message) {
        String key = "forum:" + action + ":daily:" + userId + ":" + LocalDate.now();
        long count = tryIncrementAndExpire(key, expireSecondsUntilTomorrow());
        if (count > limit) {
            throw BizException.param(message);
        }
    }

    /** 固定窗口限流：全量窗口（如 1 秒），返回窗口内计数。 */
    public void checkWindow(Long userId, String action, int limitSeconds, int limit, String message) {
        String window = String.valueOf(System.currentTimeMillis() / (limitSeconds * 1000L));
        String key = "forum:" + action + ":window:" + userId + ":" + window;
        long count = tryIncrementAndExpire(key, limitSeconds + 1L);
        if (count > limit) {
            throw BizException.param(message);
        }
    }

    private long tryIncrementAndExpire(String key, long ttlSeconds) {
        try {
            Long count = redisTemplate.opsForValue().increment(key);
            if (count != null && count == 1L) {
                redisTemplate.expire(key, java.time.Duration.ofSeconds(ttlSeconds));
            }
            return count == null ? 0L : count;
        } catch (Exception e) {
            log.warn("rate limit redis degrade, allow: {}", e.getMessage());
            return 0L;
        }
    }

    private long expireSecondsUntilTomorrow() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime tomorrow = now.plusDays(1).toLocalDate().atStartOfDay();
        return ChronoUnit.SECONDS.between(now, tomorrow) + 1;
    }
}