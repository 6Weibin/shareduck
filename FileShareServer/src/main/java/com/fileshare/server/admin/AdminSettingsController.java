package com.fileshare.server.admin;

import com.fileshare.server.config.RuntimeSettings;
import com.fileshare.server.file.FileProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端运行时设置接口。
 *
 * @author by AI.Coding
 */
@RestController
@RequestMapping("/api/admin/settings")
public class AdminSettingsController {

    private final RuntimeSettings runtimeSettings;
    private final FileProperties fileProperties;

    public AdminSettingsController(RuntimeSettings runtimeSettings, FileProperties fileProperties) {
        this.runtimeSettings = runtimeSettings;
        this.fileProperties = fileProperties;
    }

    /**
     * 读取当前生效设置与 yml 默认值。
     *
     * @return 设置响应
     */
    @GetMapping
    public AdminSettingsResponse getSettings() {
        return buildResponse();
    }

    /**
     * 保存上传类型白名单，保存后立即生效。
     *
     * @param requestBody 请求
     * @return 更新后的设置
     */
    @PutMapping("/file-types")
    public AdminSettingsResponse saveFileTypes(@RequestBody(required = false) FileTypesRequest requestBody) {
        runtimeSettings.saveAllowedExtensions(requestBody == null ? null : requestBody.getExtensions());
        return buildResponse();
    }

    /**
     * 保存不活跃用户天数，保存后立即生效。
     *
     * @param requestBody 请求
     * @return 更新后的设置
     */
    @PutMapping("/inactive-days")
    public AdminSettingsResponse saveInactiveDays(@RequestBody(required = false) InactiveDaysRequest requestBody) {
        runtimeSettings.saveInactiveDays(requestBody == null ? null : requestBody.getDays());
        return buildResponse();
    }

    private AdminSettingsResponse buildResponse() {
        AdminSettingsResponse response = new AdminSettingsResponse();
        response.setAllowedExtensions(runtimeSettings.getAllowedExtensions());
        response.setDefaultExtensions(runtimeSettings.getDefaultAllowedExtensions());
        response.setExtensionCount(runtimeSettings.getAllowedExtensions().size());
        response.setInactiveDays(runtimeSettings.getInactiveDays());
        response.setDefaultInactiveDays(runtimeSettings.getDefaultInactiveDays());
        response.setMaxFileSizeBytes(fileProperties.getMaxSize().toBytes());
        response.setPublicRetentionDays(fileProperties.getPublicRetentionMinutes() / (60L * 24L));
        response.setPrivateRetentionDays(fileProperties.getPrivateRetentionMinutes() / (60L * 24L));
        response.setCleanupIntervalMs(fileProperties.getCleanupIntervalMs());
        response.setCleanupBatchSize(fileProperties.getCleanupBatchSize());
        return response;
    }
}
