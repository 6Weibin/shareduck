package com.fileshare.server.admin;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import com.fileshare.server.chat.PrivateChatSessionRegistry;
import com.fileshare.server.user.UserRecord;
import com.fileshare.server.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * IP 黑名单业务服务。
 *
 * @author by AI.Coding
 */
@Service
public class BlacklistService {

    private static final int MAX_REASON_LENGTH = 100;

    private final BlacklistRepository repository;
    private final UserRepository userRepository;
    private final PrivateChatSessionRegistry sessionRegistry;

    public BlacklistService(BlacklistRepository repository, UserRepository userRepository,
                            PrivateChatSessionRegistry sessionRegistry) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.sessionRegistry = sessionRegistry;
    }

    public List<BlacklistResponse> list() {
        return repository.findAll().stream().map(BlacklistResponse::from).collect(Collectors.toList());
    }

    /**
     * 添加黑名单并立即关闭该 IP 已建立的聊天连接。
     *
     * @param request 请求
     * @return 新记录
     */
    public BlacklistResponse add(BlacklistRequest request) {
        String ipAddress = request == null || !StringUtils.hasText(request.getIpAddress())
                ? null : request.getIpAddress().trim();
        if (!isValidIp(ipAddress)) {
            throw new AdminException(HttpStatus.BAD_REQUEST, "BLACKLIST_INVALID", "IP 地址格式不正确");
        }
        String reason = request.getReason();
        if (reason != null) {
            reason = reason.trim();
            if (reason.length() > MAX_REASON_LENGTH) {
                throw new AdminException(HttpStatus.BAD_REQUEST, "BLACKLIST_INVALID", "原因不能超过 100 个字符");
            }
            if (reason.length() == 0) {
                reason = null;
            }
        }
        LocalDateTime now = LocalDateTime.now();
        repository.create(ipAddress, reason, now);

        UserRecord user = userRepository.findByIpAddress(ipAddress);
        if (user != null) {
            sessionRegistry.closeUserSessions(user.getId());
            userRepository.markOffline(ipAddress, now);
        }
        BlacklistRecord record = repository.findByIp(ipAddress);
        return BlacklistResponse.from(record);
    }

    /**
     * 移出黑名单，立即恢复该 IP 后续访问。
     *
     * @param id 记录 ID
     */
    public void remove(Long id) {
        BlacklistRecord record = repository.findById(id);
        if (record == null) {
            throw new AdminException(HttpStatus.NOT_FOUND, "BLACKLIST_NOT_FOUND", "黑名单记录不存在");
        }
        repository.deleteById(id);
    }

    /**
     * 判断 IP 是否在黑名单中。
     *
     * @param ipAddress IP 地址
     * @return true 表示已拉黑
     */
    public boolean isBlacklisted(String ipAddress) {
        return StringUtils.hasText(ipAddress) && repository.findByIp(ipAddress.trim()) != null;
    }

    private boolean isValidIp(String value) {
        if (!StringUtils.hasText(value)) {
            return false;
        }
        if (value.matches("^(\\d{1,3}\\.){3}\\d{1,3}$")) {
            String[] parts = value.split("\\.");
            for (String part : parts) {
                int number = Integer.parseInt(part);
                if (number < 0 || number > 255) {
                    return false;
                }
            }
            return true;
        }
        if (value.contains(":") && value.matches("^[0-9a-fA-F:.]+$")) {
            try {
                return InetAddress.getByName(value) instanceof Inet6Address;
            } catch (Exception ex) {
                return false;
            }
        }
        return false;
    }
}
