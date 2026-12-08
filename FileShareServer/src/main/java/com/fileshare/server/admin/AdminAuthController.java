package com.fileshare.server.admin;

import java.util.LinkedHashMap;
import java.util.Map;

import javax.servlet.http.HttpServletRequest;

import com.fileshare.server.user.ClientIpResolver;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员认证接口。
 *
 * @author by AI.Coding
 */
@RestController
@RequestMapping("/api/admin/auth")
public class AdminAuthController {

    private final AdminAuthService authService;
    private final ClientIpResolver clientIpResolver;

    public AdminAuthController(AdminAuthService authService, ClientIpResolver clientIpResolver) {
        this.authService = authService;
        this.clientIpResolver = clientIpResolver;
    }

    /**
     * 密码登录。
     *
     * @param requestBody 登录请求
     * @param request HTTP 请求
     * @return 登录响应
     */
    @PostMapping("/login")
    public ResponseEntity<AdminLoginResponse> login(@RequestBody(required = false) AdminLoginRequest requestBody,
                                                    HttpServletRequest request) {
        String ipAddress = clientIpResolver.resolve(request);
        AdminLoginResponse response = authService.login(
                requestBody == null ? null : requestBody.getPassword(), ipAddress);
        return ResponseEntity.ok()
                .header("Cache-Control", "no-store")
                .body(response);
    }

    /**
     * 注销当前会话。
     *
     * @param token 当前 token
     * @return 空响应
     */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestHeader(AdminAuthFilter.TOKEN_HEADER) String token) {
        authService.logout(token);
        return ResponseEntity.noContent().build();
    }

    /**
     * 校验当前会话。
     *
     * @param token 当前 token
     * @return 会话有效期
     */
    @GetMapping("/session")
    public ResponseEntity<Map<String, Object>> session(
            @RequestHeader(AdminAuthFilter.TOKEN_HEADER) String token) {
        AdminSessionRecord record = authService.validate(token);
        if (record == null) {
            throw new AdminException(HttpStatus.UNAUTHORIZED, "ADMIN_UNAUTHORIZED", "登录已失效，请重新登录");
        }
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("valid", true);
        body.put("expiresAt", record.getExpiresAt());
        body.put("lastAccessAt", record.getLastAccessAt());
        return ResponseEntity.ok(body);
    }

    /**
     * 修改管理员密码。
     *
     * @param token 当前 token
     * @param requestBody 修改密码请求
     * @return 空响应
     */
    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(
            @RequestHeader(AdminAuthFilter.TOKEN_HEADER) String token,
            @RequestBody(required = false) AdminPasswordRequest requestBody) {
        authService.changePassword(token,
                requestBody == null ? null : requestBody.getCurrentPassword(),
                requestBody == null ? null : requestBody.getNewPassword());
        return ResponseEntity.noContent().build();
    }
}
