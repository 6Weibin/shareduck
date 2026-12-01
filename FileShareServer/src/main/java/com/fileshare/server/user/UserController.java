package com.fileshare.server.user;

import java.util.List;

import javax.servlet.http.HttpServletRequest;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * IP 用户接口控制器。
 *
 * @author by AI.Coding
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    /**
     * 创建 IP 用户接口控制器。
     *
     * @param userService 用户业务服务
     */
    public UserController(UserService userService) {
        this.userService = userService;
    }

    /**
     * 获取当前请求 IP 对应用户。
     *
     * @param request HTTP 请求
     * @return 当前用户
     */
    @GetMapping("/current")
    public UserResponse getCurrentUser(HttpServletRequest request) {
        return userService.getCurrentUser(request);
    }

    /**
     * 刷新当前用户心跳。
     *
     * @param request HTTP 请求
     * @return 当前用户
     */
    @PostMapping("/current/heartbeat")
    public UserResponse heartbeat(HttpServletRequest request) {
        return userService.heartbeat(request);
    }

    /**
     * 查询用户列表，包含在线和离线用户。
     *
     * @param request HTTP 请求
     * @return 用户列表
     */
    @GetMapping("/online")
    public List<UserResponse> listOnlineUsers(HttpServletRequest request) {
        return userService.listOnlineUsers(request);
    }

    /**
     * 修改当前用户备注名。
     *
     * @param request HTTP 请求
     * @param requestBody 修改备注请求
     * @return 更新后的当前用户
     */
    @PutMapping("/current/remark")
    public UserResponse updateRemark(HttpServletRequest request, @RequestBody(required = false) UpdateRemarkRequest requestBody) {
        return userService.updateRemark(request, requestBody);
    }
}
