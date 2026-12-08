package com.fileshare.server.admin;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.net.InetAddress;
import java.nio.file.Paths;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;
import java.util.stream.Collectors;

import com.fileshare.server.config.RuntimeSettings;
import com.fileshare.server.file.FileProperties;
import com.fileshare.server.user.UserProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import oshi.SystemInfo;
import oshi.hardware.CentralProcessor;
import oshi.hardware.GlobalMemory;
import oshi.hardware.HardwareAbstractionLayer;
import oshi.hardware.NetworkIF;
import oshi.software.os.OSFileStore;
import oshi.software.os.OSProcess;
import oshi.software.os.OperatingSystem;

/**
 * 管理端服务监控快照服务，只读、不落库、不保留历史。
 *
 * @author by AI.Coding
 */
@Service
public class AdminMonitorService {

    private static final long CACHE_MS = 1_000L;

    private final JdbcTemplate jdbcTemplate;
    private final FileProperties fileProperties;
    private final UserProperties userProperties;
    private final AdminProperties adminProperties;
    private final RuntimeSettings runtimeSettings;
    private final Environment environment;

    @Value("${server.port:8080}")
    private int serverPort;

    @Value("${server.servlet.context-path:}")
    private String contextPath;

    private volatile SystemInfo systemInfo;
    private long[] previousCpuTicks;
    private final Map<Integer, NetworkSample> previousNetwork = new HashMap<Integer, NetworkSample>();
    private volatile Map<String, Object> cached;
    private volatile long cachedAt;

    public AdminMonitorService(JdbcTemplate jdbcTemplate, FileProperties fileProperties,
                               UserProperties userProperties, AdminProperties adminProperties,
                               RuntimeSettings runtimeSettings, Environment environment) {
        this.jdbcTemplate = jdbcTemplate;
        this.fileProperties = fileProperties;
        this.userProperties = userProperties;
        this.adminProperties = adminProperties;
        this.runtimeSettings = runtimeSettings;
        this.environment = environment;
    }

    /**
     * 获取监控快照，1 秒内复用同一结果。
     *
     * @return 监控快照
     */
    public Map<String, Object> snapshot() {
        long now = System.currentTimeMillis();
        Map<String, Object> value = cached;
        if (value != null && now - cachedAt < CACHE_MS) {
            return value;
        }
        synchronized (this) {
            if (cached != null && now - cachedAt < CACHE_MS) {
                return cached;
            }
            Map<String, Object> response = new LinkedHashMap<String, Object>();
            response.put("sampledAt", LocalDateTime.now());
            response.put("resources", buildResources());
            response.put("system", buildSystem());
            response.put("deployment", buildDeployment());
            response.put("files", buildFiles());
            response.put("processes", buildProcesses());
            cached = response;
            cachedAt = now;
            return response;
        }
    }

    private SystemInfo systemInfo() {
        if (systemInfo == null) {
            synchronized (this) {
                if (systemInfo == null) {
                    systemInfo = new SystemInfo();
                }
            }
        }
        return systemInfo;
    }

    private Map<String, Object> buildResources() {
        try {
            SystemInfo info = systemInfo();
            HardwareAbstractionLayer hardware = info.getHardware();
            Map<String, Object> resources = new LinkedHashMap<String, Object>();
            resources.put("available", true);

            Map<String, Object> cpu = new LinkedHashMap<String, Object>();
            CentralProcessor processor = hardware.getProcessor();
            long[] ticks = processor.getSystemCpuLoadTicks();
            double cpuLoad = previousCpuTicks == null ? 0d
                    : processor.getSystemCpuLoadBetweenTicks(previousCpuTicks);
            previousCpuTicks = ticks;
            cpu.put("usagePercent", round(cpuLoad * 100d));
            cpu.put("cores", processor.getLogicalProcessorCount());
            double[] loadAverage = processor.getSystemLoadAverage(3);
            List<Double> loads = new ArrayList<Double>();
            for (double value : loadAverage) {
                loads.add(value < 0 ? null : round(value));
            }
            cpu.put("loadAverage", loads);
            OSProcess self = info.getOperatingSystem().getCurrentProcess();
            cpu.put("processUsagePercent", self == null ? 0d : round(self.getProcessCpuLoadCumulative() * 100d));
            resources.put("cpu", cpu);

            GlobalMemory memory = hardware.getMemory();
            Map<String, Object> memoryMap = new LinkedHashMap<String, Object>();
            long total = memory.getTotal();
            long available = memory.getAvailable();
            memoryMap.put("totalBytes", total);
            memoryMap.put("usedBytes", total - available);
            memoryMap.put("availableBytes", available);
            memoryMap.put("usagePercent", total <= 0 ? 0d : round((total - available) * 100d / total));
            memoryMap.put("swapTotalBytes", memory.getVirtualMemory().getSwapTotal());
            memoryMap.put("swapUsedBytes", memory.getVirtualMemory().getSwapUsed());
            MemoryUsage heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
            memoryMap.put("jvmHeapUsedBytes", heap.getUsed());
            memoryMap.put("jvmHeapMaxBytes", heap.getMax());
            memoryMap.put("jvmHeapUsagePercent", heap.getMax() <= 0 ? 0d
                    : round(heap.getUsed() * 100d / heap.getMax()));
            resources.put("memory", memoryMap);

            Map<String, Object> disk = buildDisk(info.getOperatingSystem());
            resources.put("disk", disk);

            Map<String, Object> network = buildNetwork(hardware);
            resources.put("network", network);
            return resources;
        } catch (Throwable ex) {
            return unavailable("资源指标采集失败：" + ex.getMessage());
        }
    }

    private Map<String, Object> buildDisk(OperatingSystem os) {
        Map<String, Object> disk = new LinkedHashMap<String, Object>();
        String uploadDir = Paths.get(fileProperties.getStorageDir()).toAbsolutePath().normalize().toString();
        OSFileStore selected = null;
        int bestMountLength = -1;
        List<OSFileStore> stores = os.getFileSystem().getFileStores();
        for (OSFileStore store : stores) {
            String mount = store.getMount();
            if (mount != null && uploadDir.startsWith(mount) && mount.length() > bestMountLength) {
                selected = store;
                bestMountLength = mount.length();
            }
        }
        if (selected == null && !stores.isEmpty()) {
            selected = stores.get(0);
        }
        if (selected == null) {
            disk.put("available", false);
            disk.put("reason", "未找到上传目录所在的文件系统");
            return disk;
        }
        selected.updateAttributes();
        long total = selected.getTotalSpace();
        long usable = selected.getUsableSpace();
        disk.put("available", true);
        disk.put("name", selected.getName());
        disk.put("mount", selected.getMount());
        disk.put("fsType", selected.getType());
        disk.put("totalBytes", total);
        disk.put("usedBytes", Math.max(0L, total - usable));
        disk.put("usableBytes", usable);
        disk.put("usagePercent", total <= 0 ? 0d : round((total - usable) * 100d / total));
        disk.put("uploadDir", uploadDir);
        return disk;
    }

    private Map<String, Object> buildNetwork(HardwareAbstractionLayer hardware) {
        Map<String, Object> network = new LinkedHashMap<String, Object>();
        List<Map<String, Object>> interfaces = new ArrayList<Map<String, Object>>();
        long totalRxRate = 0L;
        long totalTxRate = 0L;
        long now = System.currentTimeMillis();
        for (NetworkIF networkIF : hardware.getNetworkIFs()) {
            try {
                networkIF.updateAttributes();
                long rx = networkIF.getBytesRecv();
                long tx = networkIF.getBytesSent();
                NetworkSample previous = previousNetwork.get(networkIF.getIndex());
                long rxRate = 0L;
                long txRate = 0L;
                if (previous != null && now > previous.timestamp) {
                    long elapsed = Math.max(1L, now - previous.timestamp);
                    rxRate = Math.max(0L, (rx - previous.rxBytes) * 1000L / elapsed);
                    txRate = Math.max(0L, (tx - previous.txBytes) * 1000L / elapsed);
                }
                previousNetwork.put(networkIF.getIndex(), new NetworkSample(rx, tx, now));
                totalRxRate += rxRate;
                totalTxRate += txRate;

                Map<String, Object> item = new LinkedHashMap<String, Object>();
                item.put("index", networkIF.getIndex());
                item.put("name", networkIF.getName());
                item.put("displayName", networkIF.getDisplayName());
                item.put("mac", networkIF.getMacaddr());
                item.put("ipv4", networkIF.getIPv4addr());
                item.put("ipv6", networkIF.getIPv6addr());
                item.put("speedBps", networkIF.getSpeed());
                item.put("status", networkIF.getIfOperStatus().name());
                item.put("rxBytes", rx);
                item.put("txBytes", tx);
                item.put("rxBytesPerSecond", rxRate);
                item.put("txBytesPerSecond", txRate);
                interfaces.add(item);
            } catch (RuntimeException ignored) {
                // 单个网卡异常不影响其他网卡。
            }
        }
        network.put("available", true);
        network.put("interfaces", interfaces);
        network.put("rxBytesPerSecond", totalRxRate);
        network.put("txBytesPerSecond", totalTxRate);
        return network;
    }

    private Map<String, Object> buildSystem() {
        try {
            SystemInfo info = systemInfo();
            OperatingSystem os = info.getOperatingSystem();
            HardwareAbstractionLayer hardware = info.getHardware();
            Map<String, Object> system = new LinkedHashMap<String, Object>();
            system.put("available", true);
            system.put("hostname", InetAddress.getLocalHost().getHostName());
            system.put("osFamily", os.getFamily());
            system.put("osVersion", os.getVersionInfo().getVersion());
            system.put("osBuild", os.getVersionInfo().getBuildNumber());
            system.put("architecture", System.getProperty("os.arch"));
            system.put("cpuModel", hardware.getProcessor().getProcessorIdentifier().getName());
            system.put("cores", hardware.getProcessor().getLogicalProcessorCount());
            system.put("totalMemoryBytes", hardware.getMemory().getTotal());
            system.put("javaVersion", System.getProperty("java.version"));
            system.put("javaVendor", System.getProperty("java.vendor"));
            system.put("jvm", System.getProperty("java.vm.name"));
            system.put("pid", os.getProcessId());
            system.put("timezone", TimeZone.getDefault().getID());
            long bootTime = os.getSystemBootTime();
            system.put("bootTime", bootTime <= 0 ? null : Instant.ofEpochSecond(bootTime).toString());
            system.put("uptimeSeconds", os.getSystemUptime());
            return system;
        } catch (Throwable ex) {
            return unavailable("系统信息采集失败：" + ex.getMessage());
        }
    }

    private Map<String, Object> buildDeployment() {
        try {
            Map<String, Object> deployment = new LinkedHashMap<String, Object>();
            deployment.put("available", true);
            deployment.put("port", serverPort);
            deployment.put("contextPath", contextPath == null ? "" : contextPath);
            deployment.put("profiles", String.join(",", environment.getActiveProfiles()));
            deployment.put("workDir", System.getProperty("user.dir"));
            deployment.put("uploadDir", Paths.get(fileProperties.getStorageDir()).toAbsolutePath().normalize().toString());
            deployment.put("database", environment.getProperty("spring.datasource.url", ""));
            deployment.put("maxFileSizeBytes", fileProperties.getMaxSize().toBytes());
            deployment.put("publicRetentionDays", fileProperties.getPublicRetentionMinutes() / (60L * 24L));
            deployment.put("privateRetentionDays", fileProperties.getPrivateRetentionMinutes() / (60L * 24L));
            deployment.put("cleanupIntervalMs", fileProperties.getCleanupIntervalMs());
            deployment.put("cleanupBatchSize", fileProperties.getCleanupBatchSize());
            deployment.put("allowedExtensionCount", runtimeSettings.getAllowedExtensions().size());
            deployment.put("onlineTimeoutSeconds", userProperties.getOnlineTimeoutSeconds());
            deployment.put("adminEntry", "桌面身份菜单");
            deployment.put("adminSessionIdleMinutes", adminProperties.getSessionIdleMinutes());
            deployment.put("adminSessionAbsoluteHours", adminProperties.getSessionAbsoluteHours());
            return deployment;
        } catch (RuntimeException ex) {
            return unavailable("部署配置读取失败：" + ex.getMessage());
        }
    }

    private Map<String, Object> buildFiles() {
        try {
            LocalDateTime now = LocalDateTime.now();
            Map<String, Object> files = new LinkedHashMap<String, Object>();
            files.put("available", true);
            Long totalCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM fs_file", Long.class);
            Long totalBytes = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(size_bytes), 0) FROM fs_file", Long.class);
            Long publicCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM fs_file f WHERE NOT EXISTS "
                            + "(SELECT 1 FROM fs_private_share ps WHERE ps.file_id = f.id)", Long.class);
            Long publicBytes = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(f.size_bytes), 0) FROM fs_file f WHERE NOT EXISTS "
                            + "(SELECT 1 FROM fs_private_share ps WHERE ps.file_id = f.id)", Long.class);
            Long privateCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM fs_file f WHERE EXISTS "
                            + "(SELECT 1 FROM fs_private_share ps WHERE ps.file_id = f.id)", Long.class);
            Long privateBytes = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(f.size_bytes), 0) FROM fs_file f WHERE EXISTS "
                            + "(SELECT 1 FROM fs_private_share ps WHERE ps.file_id = f.id)", Long.class);
            files.put("totalCount", totalCount == null ? 0L : totalCount);
            files.put("totalBytes", totalBytes == null ? 0L : totalBytes);
            files.put("publicCount", publicCount == null ? 0L : publicCount);
            files.put("publicBytes", publicBytes == null ? 0L : publicBytes);
            files.put("privateCount", privateCount == null ? 0L : privateCount);
            files.put("privateBytes", privateBytes == null ? 0L : privateBytes);

            List<Map<String, Object>> categories = new ArrayList<Map<String, Object>>();
            jdbcTemplate.query(
                    "SELECT category, COUNT(*) AS file_count, COALESCE(SUM(size_bytes), 0) AS file_bytes "
                            + "FROM fs_file GROUP BY category ORDER BY file_count DESC",
                    rs -> {
                        Map<String, Object> item = new LinkedHashMap<String, Object>();
                        item.put("category", rs.getString("category"));
                        item.put("count", rs.getLong("file_count"));
                        item.put("bytes", rs.getLong("file_bytes"));
                        categories.add(item);
                    });
            files.put("categories", categories);
            Long expiringSoon = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM fs_file WHERE expires_at IS NOT NULL AND expires_at > ? AND expires_at <= ?",
                    Long.class, Timestamp.valueOf(now), Timestamp.valueOf(now.plusHours(24L)));
            Long expired = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM fs_file WHERE expires_at IS NOT NULL AND expires_at <= ?",
                    Long.class, Timestamp.valueOf(now));
            files.put("expiringSoonCount", expiringSoon == null ? 0L : expiringSoon);
            files.put("expiredCount", expired == null ? 0L : expired);
            return files;
        } catch (RuntimeException ex) {
            return unavailable("文件统计失败：" + ex.getMessage());
        }
    }

    private List<Map<String, Object>> buildProcesses() {
        try {
            OperatingSystem os = systemInfo().getOperatingSystem();
            List<OSProcess> processes = new ArrayList<OSProcess>(os.getProcesses());
            processes.sort(Comparator.comparingDouble(OSProcess::getProcessCpuLoadCumulative).reversed());
            return processes.stream().limit(8).map(process -> {
                Map<String, Object> item = new LinkedHashMap<String, Object>();
                item.put("pid", process.getProcessID());
                item.put("name", process.getName());
                item.put("cpuPercent", round(process.getProcessCpuLoadCumulative() * 100d));
                item.put("memoryBytes", process.getResidentSetSize());
                return item;
            }).collect(Collectors.toList());
        } catch (Throwable ex) {
            List<Map<String, Object>> failed = new ArrayList<Map<String, Object>>();
            Map<String, Object> item = new LinkedHashMap<String, Object>();
            item.put("available", false);
            item.put("reason", "进程列表采集失败：" + ex.getMessage());
            failed.add(item);
            return failed;
        }
    }

    private Map<String, Object> unavailable(String reason) {
        Map<String, Object> value = new LinkedHashMap<String, Object>();
        value.put("available", false);
        value.put("reason", reason);
        return value;
    }

    private double round(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return 0d;
        }
        return Math.round(value * 10d) / 10d;
    }

    private static class NetworkSample {
        private final long rxBytes;
        private final long txBytes;
        private final long timestamp;

        private NetworkSample(long rxBytes, long txBytes, long timestamp) {
            this.rxBytes = rxBytes;
            this.txBytes = txBytes;
            this.timestamp = timestamp;
        }
    }
}
