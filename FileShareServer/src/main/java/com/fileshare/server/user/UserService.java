package com.fileshare.server.user;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import javax.servlet.http.HttpServletRequest;

import com.fileshare.server.config.RuntimeSettings;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

/**
 * IP 用户业务服务。
 *
 * @author by AI.Coding
 */
@Service
public class UserService {

    private static final String STATUS_ACTIVE = "active";
    private static final String STATUS_OFFLINE = "offline";
    private static final int MAX_REMARK_LENGTH = 30;

    private final ClientIpResolver clientIpResolver;
    private final UserRepository userRepository;
    private final UserProperties userProperties;
    private final RuntimeSettings runtimeSettings;

    /**
     * 创建 IP 用户业务服务。
     *
     * @param clientIpResolver IP 解析器
     * @param userRepository 用户仓库
     * @param userProperties 用户配置
     * @param runtimeSettings 运行时设置
     */
    public UserService(ClientIpResolver clientIpResolver, UserRepository userRepository,
                       UserProperties userProperties, RuntimeSettings runtimeSettings) {
        this.clientIpResolver = clientIpResolver;
        this.userRepository = userRepository;
        this.userProperties = userProperties;
        this.runtimeSettings = runtimeSettings;
    }

    /**
     * 获取当前 IP 用户，并刷新最近访问时间。
     *
     * @param request HTTP 请求
     * @return 当前用户响应
     */
    public UserResponse getCurrentUser(HttpServletRequest request) {
        String ipAddress = resolveIp(request);
        LocalDateTime now = LocalDateTime.now();
        UserRecord record = getOrCreate(ipAddress, now);
        record = userRepository.touchLastSeen(ipAddress, now);
        return toResponse(record, ipAddress);
    }

    /**
     * 刷新当前 IP 用户心跳。
     *
     * @param request HTTP 请求
     * @return 当前用户响应
     */
    public UserResponse heartbeat(HttpServletRequest request) {
        String ipAddress = resolveIp(request);
        LocalDateTime now = LocalDateTime.now();
        getOrCreate(ipAddress, now);
        UserRecord record = userRepository.touchHeartbeat(ipAddress, now);
        return UserResponse.from(record, true, STATUS_ACTIVE);
    }

    /**
     * 查询全部用户列表，并按心跳时间计算在线或离线状态。
     *
     * @param request HTTP 请求
     * @return 用户响应列表
     */
    public List<UserResponse> listOnlineUsers(HttpServletRequest request) {
        String currentIpAddress = resolveIp(request);
        // 用户列表需要展示历史访问过的用户，但离线超过配置天数的用户自动移除，当前用户始终保留。
        LocalDateTime activeSince = LocalDateTime.now().minusDays(runtimeSettings.getInactiveDays());
        return userRepository.findUsersSeenSince(activeSince, currentIpAddress).stream()
                .map(record -> toResponse(record, currentIpAddress))
                .collect(Collectors.toList());
    }

    /**
     * 修改当前 IP 用户备注名。
     *
     * @param request HTTP 请求
     * @param requestBody 修改备注请求
     * @return 更新后的当前用户响应
     */
    public UserResponse updateRemark(HttpServletRequest request, UpdateRemarkRequest requestBody) {
        String ipAddress = resolveIp(request);
        LocalDateTime now = LocalDateTime.now();
        getOrCreate(ipAddress, now);

        String remarkName = requestBody == null ? null : requestBody.getRemarkName();
        String normalizedRemarkName = normalizeRemarkName(remarkName);
        UserRecord record = userRepository.updateRemark(ipAddress, normalizedRemarkName, now);
        return toResponse(record, ipAddress);
    }

    /**
     * 获取或创建当前请求 IP 对应的用户记录，供同进程业务模块复用。
     *
     * @param request HTTP 请求
     * @return 当前用户记录
     */
    public UserRecord getOrCreateCurrentUserRecord(HttpServletRequest request) {
        String ipAddress = resolveIp(request);
        LocalDateTime now = LocalDateTime.now();
        UserRecord record = getOrCreate(ipAddress, now);
        // 文件上传也属于用户访问行为，顺带刷新最近访问时间。
        return userRepository.touchLastSeen(ipAddress, now);
    }

    /**
     * 根据 IP 获取或创建用户。
     *
     * @param ipAddress IP 地址
     * @param now 当前时间
     * @return 用户记录
     */
    private UserRecord getOrCreate(String ipAddress, LocalDateTime now) {
        UserRecord record = userRepository.findByIpAddress(ipAddress);
        if (record != null) {
            return record;
        }
        // 首次访问自动入库，后续所有接口都复用同一条 IP 用户记录。
        return userRepository.create(ipAddress, now);
    }

    /**
     * 解析请求 IP 并做基础校验。
     *
     * @param request HTTP 请求
     * @return IP 地址
     */
    private String resolveIp(HttpServletRequest request) {
        String ipAddress = clientIpResolver.resolve(request);
        if (!StringUtils.hasText(ipAddress)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot resolve client IP");
        }
        return ipAddress.trim();
    }

    /**
     * 规范化备注名。
     *
     * @param remarkName 原始备注名
     * @return 规范化备注名，null 表示清空
     */
    private String normalizeRemarkName(String remarkName) {
        if (!StringUtils.hasText(remarkName)) {
            return null;
        }
        String trimmedRemarkName = remarkName.trim();
        if (trimmedRemarkName.length() == 0) {
            return null;
        }
        if (trimmedRemarkName.length() > MAX_REMARK_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Remark name must not exceed 30 characters");
        }
        return trimmedRemarkName;
    }

    /**
     * 转换用户响应并计算当前状态。
     *
     * @param record 用户记录
     * @param currentIpAddress 当前请求 IP
     * @return 用户响应
     */
    private UserResponse toResponse(UserRecord record, String currentIpAddress) {
        String status = isActive(record) ? STATUS_ACTIVE : STATUS_OFFLINE;
        return UserResponse.from(record, currentIpAddress.equals(record.getIpAddress()), status);
    }

    /**
     * 判断用户是否仍处于心跳在线状态。
     *
     * @param record 用户记录
     * @return true 表示在线
     */
    private boolean isActive(UserRecord record) {
        if (record.getLastHeartbeatAt() == null) {
            return false;
        }
        LocalDateTime threshold = LocalDateTime.now().minusSeconds(userProperties.getOnlineTimeoutSeconds());
        return !record.getLastHeartbeatAt().isBefore(threshold);
    }
}
