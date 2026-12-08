package com.fileshare.server.admin;

import java.time.LocalDateTime;

import com.fileshare.server.user.UserRecord;
import com.fileshare.server.user.UserRepository;
import org.springframework.stereotype.Service;

/**
 * 管理员系统用户，用于承载管理员上传文件的归属。
 *
 * @author by AI.Coding
 */
@Service
public class AdminSystemUserService {

    public static final String ADMIN_IP = "__admin__";
    public static final String ADMIN_DISPLAY_NAME = "超级管理员";

    private final UserRepository userRepository;

    public AdminSystemUserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * 获取或创建管理员系统用户。
     *
     * @return 系统用户
     */
    public UserRecord getOrCreate() {
        UserRecord existing = userRepository.findByIpAddress(ADMIN_IP);
        if (existing != null) {
            return existing;
        }
        // 1920 年作为历史时间，确保不会进入普通用户列表。
        return userRepository.createSystemUser(ADMIN_IP, ADMIN_DISPLAY_NAME,
                LocalDateTime.of(1920, 1, 1, 0, 0));
    }
}
