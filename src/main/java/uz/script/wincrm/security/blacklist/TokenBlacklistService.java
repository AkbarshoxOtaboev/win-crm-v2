package uz.script.wincrm.security.blacklist;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
@RequiredArgsConstructor
public class TokenBlacklistService {
    private static final long REDIS_COOLDOWN_MS = 15_000;

    private final StringRedisTemplate redisTemplate;
    private volatile long redisDownUntil;

    public void blacklist(String token, long expirationMillis) {
        if (System.currentTimeMillis() < redisDownUntil) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(token, "blacklisted",
                    Duration.ofMillis(expirationMillis));
        } catch (Exception e) {
            markRedisDown();
        }
    }

    public boolean isBlacklisted(String token) {
        if (System.currentTimeMillis() < redisDownUntil) {
            return false;
        }
        try {
            Boolean marked = redisTemplate.hasKey(token);
            return Boolean.TRUE.equals(marked);
        } catch (Exception e) {
            // Redis down: do not block authenticated traffic
            markRedisDown();
            return false;
        }
    }

    private void markRedisDown() {
        redisDownUntil = System.currentTimeMillis() + REDIS_COOLDOWN_MS;
    }
}