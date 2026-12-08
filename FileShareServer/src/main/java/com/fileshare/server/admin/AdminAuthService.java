package com.fileshare.server.admin;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.annotation.PostConstruct;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 管理员密码认证与会话服务。
 *
 * @author by AI.Coding
 */
@Service
public class AdminAuthService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AdminAuthService.class);
    private static final String TOKEN_ALPHABET =
            "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
    private static final int TOKEN_BYTES = 32;
    private static final int RANDOM_PASSWORD_LENGTH = 12;

    private final AdminProperties properties;
    private final AdminCredentialRepository credentialRepository;
    private final AdminSessionRepository sessionRepository;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final SecureRandom secureRandom = new SecureRandom();
    private final Map<String, LoginAttempt> attempts = new ConcurrentHashMap<String, LoginAttempt>();

    public AdminAuthService(AdminProperties properties,
                            AdminCredentialRepository credentialRepository,
                            AdminSessionRepository sessionRepository) {
        this.properties = properties;
        this.credentialRepository = credentialRepository;
        this.sessionRepository = sessionRepository;
    }

    /**
     * 首次启动时建立密码凭据。数据库已有哈希时环境变量不再覆盖。
     */
    @PostConstruct
    public void initializeCredential() {
        if (StringUtils.hasText(credentialRepository.findPasswordHash())) {
            return;
        }
        String initialPassword = properties.getInitialPassword();
        if (!StringUtils.hasText(initialPassword)) {
            initialPassword = randomPassword();
            LOGGER.warn("Admin password was not configured. Generated initial password: {}", initialPassword);
        } else {
            LOGGER.info("Admin password initialized from FILESHARE_ADMIN_PASSWORD");
        }
        credentialRepository.savePasswordHash(passwordEncoder.encode(initialPassword), LocalDateTime.now());
    }

    /**
     * 密码登录并签发会话 token。
     *
     * @param password 密码
     * @param ipAddress 来源 IP
     * @return 登录响应
     */
    public AdminLoginResponse login(String password, String ipAddress) {
        String clientKey = StringUtils.hasText(ipAddress) ? ipAddress : "unknown";
        checkLockout(clientKey);

        String passwordHash = credentialRepository.findPasswordHash();
        if (!StringUtils.hasText(password)
                || passwordHash == null
                || !passwordEncoder.matches(password, passwordHash)) {
            recordFailure(clientKey);
            throw new AdminException(HttpStatus.UNAUTHORIZED, "ADMIN_PASSWORD_INVALID", "密码错误");
        }

        clearAttempts(clientKey);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt = now.plusHours(properties.getSessionAbsoluteHours());
        String token = generateToken();
        sessionRepository.deleteExpired(now);
        sessionRepository.create(sha256(token), now, expiresAt);
        return new AdminLoginResponse(token, expiresAt, now.plusMinutes(properties.getSessionIdleMinutes()));
    }

    /**
     * 校验 token 并刷新最近访问时间。
     *
     * @param token 明文 token
     * @return 有效会话；无效时返回 null
     */
    public AdminSessionRecord validate(String token) {
        if (!StringUtils.hasText(token)) {
            return null;
        }
        String tokenHash = sha256(token);
        AdminSessionRecord record = sessionRepository.findByHash(tokenHash);
        if (record == null) {
            return null;
        }
        LocalDateTime now = LocalDateTime.now();
        if (record.getExpiresAt() == null || !record.getExpiresAt().isAfter(now)) {
            sessionRepository.deleteByHash(tokenHash);
            return null;
        }
        LocalDateTime idleDeadline = record.getLastAccessAt() == null
                ? record.getExpiresAt()
                : record.getLastAccessAt().plusMinutes(properties.getSessionIdleMinutes());
        if (!idleDeadline.isAfter(now)) {
            sessionRepository.deleteByHash(tokenHash);
            return null;
        }
        sessionRepository.touch(tokenHash, now);
        record.setLastAccessAt(now);
        return record;
    }

    /**
     * 注销当前会话。
     *
     * @param token 明文 token
     */
    public void logout(String token) {
        if (StringUtils.hasText(token)) {
            sessionRepository.deleteByHash(sha256(token));
        }
    }

    /**
     * 修改密码，其他会话立即失效。
     *
     * @param token 当前会话 token
     * @param currentPassword 当前密码
     * @param newPassword 新密码
     */
    public void changePassword(String token, String currentPassword, String newPassword) {
        String passwordHash = credentialRepository.findPasswordHash();
        if (!StringUtils.hasText(currentPassword)
                || passwordHash == null
                || !passwordEncoder.matches(currentPassword, passwordHash)) {
            throw new AdminException(HttpStatus.BAD_REQUEST, "ADMIN_PASSWORD_INVALID", "当前密码错误");
        }
        validateNewPassword(newPassword);
        if (passwordEncoder.matches(newPassword, passwordHash)) {
            throw new AdminException(HttpStatus.BAD_REQUEST, "ADMIN_PASSWORD_UNCHANGED", "新密码不能与当前密码相同");
        }
        credentialRepository.savePasswordHash(passwordEncoder.encode(newPassword), LocalDateTime.now());
        sessionRepository.deleteAllExcept(sha256(token));
    }

    /**
     * 定期清理过期会话，避免数据库无限增长。
     */
    @Scheduled(fixedDelay = 3_600_000L, initialDelay = 600_000L)
    public void cleanupSessions() {
        int count = sessionRepository.deleteExpired(LocalDateTime.now());
        if (count > 0) {
            LOGGER.info("Cleaned expired admin sessions: {}", count);
        }
    }

    private void validateNewPassword(String newPassword) {
        if (!StringUtils.hasText(newPassword)) {
            throw new AdminException(HttpStatus.BAD_REQUEST, "ADMIN_PASSWORD_WEAK", "新密码不能为空");
        }
        String value = newPassword.trim();
        if (value.length() < 8 || value.length() > 64) {
            throw new AdminException(HttpStatus.BAD_REQUEST, "ADMIN_PASSWORD_WEAK", "新密码长度需为 8–64 位");
        }
        if (!value.matches(".*[A-Za-z].*") || !value.matches(".*\\d.*")) {
            throw new AdminException(HttpStatus.BAD_REQUEST, "ADMIN_PASSWORD_WEAK", "新密码需同时包含字母和数字");
        }
    }

    private void checkLockout(String clientKey) {
        LoginAttempt attempt = attempts.get(clientKey);
        if (attempt == null) {
            return;
        }
        synchronized (attempt) {
            if (attempt.lockedUntil > System.currentTimeMillis()) {
                long minutes = Math.max(1, (attempt.lockedUntil - System.currentTimeMillis()) / 60_000L);
                throw new AdminException(HttpStatus.TOO_MANY_REQUESTS, "ADMIN_LOCKED",
                        "尝试次数过多，请 " + minutes + " 分钟后再试");
            }
        }
    }

    private void recordFailure(String clientKey) {
        long now = System.currentTimeMillis();
        LoginAttempt attempt = attempts.computeIfAbsent(clientKey, key -> new LoginAttempt());
        synchronized (attempt) {
            long windowMillis = properties.getLockoutWindowMinutes() * 60_000L;
            if (now - attempt.windowStart > windowMillis) {
                attempt.windowStart = now;
                attempt.failures = 0;
            }
            attempt.failures++;
            if (attempt.failures >= properties.getLockoutThreshold()) {
                attempt.lockedUntil = now + properties.getLockoutMinutes() * 60_000L;
            }
        }
    }

    private void clearAttempts(String clientKey) {
        attempts.remove(clientKey);
    }

    private String generateToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String randomPassword() {
        StringBuilder builder = new StringBuilder(RANDOM_PASSWORD_LENGTH);
        for (int i = 0; i < RANDOM_PASSWORD_LENGTH; i++) {
            builder.append(TOKEN_ALPHABET.charAt(secureRandom.nextInt(TOKEN_ALPHABET.length())));
        }
        return builder.toString();
    }

    /**
     * 计算 token 的 SHA-256 摘要，只存摘要不存明文。
     *
     * @param value 明文 token
     * @return 十六进制摘要
     */
    public static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder builder = new StringBuilder(hash.length * 2);
            for (byte item : hash) {
                builder.append(String.format("%02x", item));
            }
            return builder.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }

    /**
     * 登录失败次数与锁定状态。
     */
    private static class LoginAttempt {
        private int failures;
        private long windowStart = System.currentTimeMillis();
        private long lockedUntil;
    }
}
