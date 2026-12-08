package com.fileshare.server.config;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import javax.annotation.PostConstruct;

import com.fileshare.server.admin.AdminException;
import com.fileshare.server.admin.AdminSettingRepository;
import com.fileshare.server.file.FileProperties;
import com.fileshare.server.user.UserProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 数据库覆盖配置的运行时设置。
 *
 * <p>数据库没有配置时回退到 application.yml；管理端保存后立即更新内存值，
 * 不需要重启服务。</p>
 *
 * @author by AI.Coding
 */
@Component
public class RuntimeSettings {

    public static final String KEY_ALLOWED_EXTENSIONS = "file.allowed_extensions";
    public static final String KEY_INACTIVE_DAYS = "user.inactive_days";

    private static final int MAX_EXTENSIONS = 100;
    private static final int MIN_INACTIVE_DAYS = 1;
    private static final int MAX_INACTIVE_DAYS = 365;

    private final FileProperties fileProperties;
    private final UserProperties userProperties;
    private final AdminSettingRepository settingRepository;

    private final Set<String> defaultAllowedExtensions = new LinkedHashSet<String>();
    private volatile Set<String> allowedExtensions = new LinkedHashSet<String>();
    private volatile int inactiveDays;

    public RuntimeSettings(FileProperties fileProperties, UserProperties userProperties,
                           AdminSettingRepository settingRepository) {
        this.fileProperties = fileProperties;
        this.userProperties = userProperties;
        this.settingRepository = settingRepository;
    }

    /**
     * 启动时加载数据库设置，缺失时使用 yml 默认值。
     */
    @PostConstruct
    public void initialize() {
        for (String extension : fileProperties.getAllowedExtensions()) {
            if (StringUtils.hasText(extension)) {
                defaultAllowedExtensions.add(normalizeExtension(extension));
            }
        }
        allowedExtensions = loadAllowedExtensions();
        inactiveDays = loadInactiveDays();
    }

    public List<String> getAllowedExtensions() {
        return new ArrayList<String>(allowedExtensions);
    }

    public List<String> getDefaultAllowedExtensions() {
        return new ArrayList<String>(defaultAllowedExtensions);
    }

    public boolean isAllowedExtension(String extension) {
        return StringUtils.hasText(extension)
                && allowedExtensions.contains(extension.toLowerCase(Locale.ENGLISH));
    }

    public int getInactiveDays() {
        return inactiveDays;
    }

    public int getDefaultInactiveDays() {
        return (int) userProperties.getOfflineRemovalDays();
    }

    /**
     * 保存扩展名白名单并立即生效。
     *
     * @param extensions 扩展名列表
     * @return 规范化后的扩展名
     */
    public List<String> saveAllowedExtensions(List<String> extensions) {
        List<String> normalized = normalizeExtensions(extensions);
        settingRepository.save(KEY_ALLOWED_EXTENSIONS, String.join(",", normalized), LocalDateTime.now());
        allowedExtensions = new LinkedHashSet<String>(normalized);
        return normalized;
    }

    /**
     * 保存不活跃用户天数并立即生效。
     *
     * @param days 天数
     * @return 生效值
     */
    public int saveInactiveDays(Integer days) {
        if (days == null || days < MIN_INACTIVE_DAYS || days > MAX_INACTIVE_DAYS) {
            throw new AdminException(HttpStatus.BAD_REQUEST, "SETTING_INVALID",
                    "不活跃天数需为 " + MIN_INACTIVE_DAYS + "–" + MAX_INACTIVE_DAYS + " 的整数");
        }
        settingRepository.save(KEY_INACTIVE_DAYS, String.valueOf(days), LocalDateTime.now());
        inactiveDays = days;
        return days;
    }

    private Set<String> loadAllowedExtensions() {
        String stored = settingRepository.find(KEY_ALLOWED_EXTENSIONS);
        if (!StringUtils.hasText(stored)) {
            return new LinkedHashSet<String>(defaultAllowedExtensions);
        }
        try {
            return new LinkedHashSet<String>(normalizeExtensions(split(stored)));
        } catch (AdminException ex) {
            return new LinkedHashSet<String>(defaultAllowedExtensions);
        }
    }

    private int loadInactiveDays() {
        String stored = settingRepository.find(KEY_INACTIVE_DAYS);
        if (!StringUtils.hasText(stored)) {
            return getDefaultInactiveDays();
        }
        try {
            int value = Integer.parseInt(stored.trim());
            if (value < MIN_INACTIVE_DAYS || value > MAX_INACTIVE_DAYS) {
                return getDefaultInactiveDays();
            }
            return value;
        } catch (NumberFormatException ex) {
            return getDefaultInactiveDays();
        }
    }

    private List<String> normalizeExtensions(List<String> extensions) {
        if (extensions == null || extensions.isEmpty()) {
            throw new AdminException(HttpStatus.BAD_REQUEST, "SETTING_INVALID", "至少保留一种文件类型");
        }
        Set<String> normalized = new LinkedHashSet<String>();
        for (String extension : extensions) {
            if (!StringUtils.hasText(extension)) {
                continue;
            }
            normalized.add(normalizeExtension(extension));
        }
        if (normalized.isEmpty()) {
            throw new AdminException(HttpStatus.BAD_REQUEST, "SETTING_INVALID", "至少保留一种文件类型");
        }
        if (normalized.size() > MAX_EXTENSIONS) {
            throw new AdminException(HttpStatus.BAD_REQUEST, "SETTING_INVALID",
                    "文件类型不能超过 " + MAX_EXTENSIONS + " 种");
        }
        return new ArrayList<String>(normalized);
    }

    private String normalizeExtension(String extension) {
        String value = extension.trim().toLowerCase(Locale.ENGLISH);
        if (value.startsWith(".")) {
            value = value.substring(1);
        }
        if (!value.matches("[a-z0-9]{1,16}")) {
            throw new AdminException(HttpStatus.BAD_REQUEST, "SETTING_INVALID",
                    "扩展名格式不合法：" + extension);
        }
        return value;
    }

    private List<String> split(String value) {
        List<String> items = new ArrayList<String>();
        for (String item : value.split(",")) {
            if (StringUtils.hasText(item)) {
                items.add(item.trim());
            }
        }
        return items;
    }
}
