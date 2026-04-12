package com.steelai.common.util;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 分布式锁 — 用于多实例部署时定时任务防重复执行
 */
@Component
public class RedisLock {

    private final RedisTemplate<String, Object> redisTemplate;

    public RedisLock(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * 尝试获取锁
     * @param lockKey 锁键
     * @param ttlSeconds 锁持有时间（秒）
     * @return true=获取成功
     */
    public boolean tryLock(String lockKey, int ttlSeconds) {
        Boolean result = redisTemplate.opsForValue()
                .setIfAbsent("lock:" + lockKey, "1", Duration.ofSeconds(ttlSeconds));
        return Boolean.TRUE.equals(result);
    }

    /**
     * 释放锁
     */
    public void unlock(String lockKey) {
        redisTemplate.delete("lock:" + lockKey);
    }
}
