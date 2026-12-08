import { useEffect, useMemo, useState, type ReactNode } from "react";
import {
  Activity,
  Clock,
  Cpu,
  Database,
  HardDrive,
  MemoryStick,
  Network,
  Server,
  Terminal,
} from "lucide-react";
import { fetchAdminMonitor } from "../lib/adminApi";
import { CATEGORY_LABEL, formatBytes } from "../lib/format";

type ActivityTab = "overview" | "storage" | "service";

interface ActivityWindowProps {
  controls: ReactNode;
}

interface MonitorView {
  sampledAt: string;
  resources: Record<string, unknown>;
  system: Record<string, unknown>;
  deployment: Record<string, unknown>;
  files: Record<string, unknown>;
  processes: Array<Record<string, unknown>>;
}

const PROCESS_COLORS: Record<string, string> = {
  java: "linear-gradient(135deg,#7b87ff,#3d49c9)",
  h2: "linear-gradient(135deg,#34c759,#0a9f45)",
  nginx: "linear-gradient(135deg,#ffb340,#ff8a00)",
  sshd: "linear-gradient(135deg,#a1a1aa,#6e6e73)",
};

function asRecord(value: unknown): Record<string, unknown> {
  return value && typeof value === "object" && !Array.isArray(value)
    ? (value as Record<string, unknown>)
    : {};
}

function asNumber(value: unknown, fallback = 0): number {
  return typeof value === "number" && Number.isFinite(value) ? value : fallback;
}

function asString(value: unknown, fallback = "—"): string {
  if (typeof value === "string" && value.length) return value;
  if (typeof value === "number") return String(value);
  return fallback;
}

function formatUptime(seconds: number): string {
  const days = Math.floor(seconds / 86400);
  const hours = Math.floor((seconds % 86400) / 3600);
  if (days > 0) return `${days} 天 ${hours} 小时`;
  const minutes = Math.floor((seconds % 3600) / 60);
  return `${hours} 小时 ${minutes} 分`;
}

function Sparkline({ values, max }: { values: number[]; max?: number }) {
  const width = 180;
  const height = 32;
  if (!values.length) {
    return <svg className="am-spark" viewBox={`0 0 ${width} ${height}`} />;
  }
  const peak = Math.max(1, max ?? Math.max(...values));
  const step = width / Math.max(1, values.length - 1);
  const points = values.map((value, index) => {
    const x = index * step;
    const y = height - (Math.max(0, Math.min(peak, value)) / peak) * (height - 4) - 2;
    return `${x.toFixed(1)},${y.toFixed(1)}`;
  });
  const line = points.join(" ");
  const area = `0,${height} ${line} ${width},${height}`;
  return (
    <svg className="am-spark" viewBox={`0 0 ${width} ${height}`} preserveAspectRatio="none">
      <polygon className="spark-fill" points={area} />
      <polyline points={line} />
    </svg>
  );
}

export default function ActivityWindow({ controls }: ActivityWindowProps) {
  const [tab, setTab] = useState<ActivityTab>("overview");
  const [monitor, setMonitor] = useState<MonitorView | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [history, setHistory] = useState({
    cpu: [] as number[],
    memory: [] as number[],
    disk: [] as number[],
    network: [] as number[],
  });

  useEffect(() => {
    let cancelled = false;
    const load = async () => {
      try {
        const raw = await fetchAdminMonitor();
        if (cancelled) return;
        const resources = asRecord(raw.resources);
        const memory = asRecord(resources.memory);
        const disk = asRecord(resources.disk);
        const network = asRecord(resources.network);
        const cpu = asRecord(resources.cpu);
        const view: MonitorView = {
          sampledAt: raw.sampledAt,
          resources,
          system: asRecord(raw.system),
          deployment: asRecord(raw.deployment),
          files: asRecord(raw.files),
          processes: Array.isArray(raw.processes)
            ? raw.processes.map((item) => asRecord(item))
            : [],
        };
        setMonitor(view);
        setError(null);
        setLoading(false);
        setHistory((prev) => {
          const push = (items: number[], value: number) => [...items.slice(-29), value];
          return {
            cpu: push(prev.cpu, asNumber(cpu.usagePercent)),
            memory: push(prev.memory, asNumber(memory.usagePercent)),
            disk: push(prev.disk, asNumber(disk.usagePercent)),
            network: push(
              prev.network,
              asNumber(network.rxBytesPerSecond) + asNumber(network.txBytesPerSecond),
            ),
          };
        });
      } catch (err) {
        if (cancelled) return;
        setError(err instanceof Error ? err.message : "监控数据加载失败");
        setLoading(false);
      }
    };
    void load();
    const timer = window.setInterval(() => void load(), 5_000);
    return () => {
      cancelled = true;
      window.clearInterval(timer);
    };
  }, []);

  const resources = monitor?.resources ?? {};
  const cpu = asRecord(resources.cpu);
  const memory = asRecord(resources.memory);
  const disk = asRecord(resources.disk);
  const network = asRecord(resources.network);
  const files = monitor?.files ?? {};
  const system = monitor?.system ?? {};
  const deployment = monitor?.deployment ?? {};
  const processes = monitor?.processes ?? [];

  const categories = useMemo(() => {
    const list = Array.isArray(files.categories) ? files.categories : [];
    return list.map((item) => asRecord(item));
  }, [files]);
  const totalFileBytes = asNumber(files.totalBytes);
  const maxCategoryBytes = Math.max(1, ...categories.map((item) => asNumber(item.bytes)));

  const updatedAt = monitor?.sampledAt
    ? new Date(monitor.sampledAt).toLocaleTimeString("zh-CN", { hour12: false })
    : "—";

  const networkRate =
    asNumber(network.rxBytesPerSecond) + asNumber(network.txBytesPerSecond);
  const networkPeak = Math.max(1, ...history.network);

  return (
    <>
      <div className="window-toolbar window-drag" data-drag-handle>
        {controls}
        <div className="window-title">运行状态</div>
        <div className="toolbar-spacer" />
        <div className="segmented am-tabs">
          <button className={tab === "overview" ? "active" : ""} onClick={() => setTab("overview")}>
            概览
          </button>
          <button className={tab === "storage" ? "active" : ""} onClick={() => setTab("storage")}>
            存储
          </button>
          <button className={tab === "service" ? "active" : ""} onClick={() => setTab("service")}>
            服务
          </button>
        </div>
        <span className="am-updated">更新于 {updatedAt}</span>
      </div>

      <div className="activity-body">
        {loading ? (
          <div className="empty-list">正在采集运行数据…</div>
        ) : error ? (
          <div className="empty-list">{error}</div>
        ) : tab === "overview" ? (
          <>
            <div className="am-metric-grid">
              <div className="am-metric">
                <div className="am-label">
                  <Cpu className="ic" size={13} /> CPU
                </div>
                <div className="am-value">
                  {asNumber(cpu.usagePercent).toFixed(1)}
                  <small>%</small>
                </div>
                <Sparkline values={history.cpu} max={100} />
              </div>
              <div className="am-metric">
                <div className="am-label">
                  <MemoryStick className="ic" size={13} /> 内存
                </div>
                <div className="am-value">
                  {asNumber(memory.usagePercent).toFixed(1)}
                  <small>%</small>
                </div>
                <Sparkline values={history.memory} max={100} />
              </div>
              <div className="am-metric">
                <div className="am-label">
                  <HardDrive className="ic" size={13} /> 磁盘
                </div>
                <div className="am-value">
                  {asNumber(disk.usagePercent).toFixed(1)}
                  <small>%</small>
                </div>
                <Sparkline values={history.disk} max={100} />
              </div>
              <div className="am-metric">
                <div className="am-label">
                  <Network className="ic" size={13} /> 网络
                </div>
                <div className="am-value">
                  {formatBytes(networkRate)}
                  <small>/s</small>
                </div>
                <Sparkline values={history.network} max={networkPeak} />
              </div>
            </div>

            <section className="am-section">
              <div className="am-section-head">
                系统信息
                <span>本机</span>
              </div>
              <div className="am-info-grid">
                <div className="am-info"><span className="k">主机名</span><span className="v">{asString(system.hostname)}</span></div>
                <div className="am-info"><span className="k">操作系统</span><span className="v">{asString(system.osFamily)} {asString(system.osVersion, "")}</span></div>
                <div className="am-info"><span className="k">CPU</span><span className="v">{asString(system.cpuModel)}</span></div>
                <div className="am-info"><span className="k">核心数</span><span className="v">{asNumber(system.cores)}</span></div>
                <div className="am-info"><span className="k">运行时长</span><span className="v">{formatUptime(asNumber(system.uptimeSeconds))}</span></div>
                <div className="am-info"><span className="k">Java</span><span className="v">{asString(system.javaVersion)} · {asString(system.jvm)}</span></div>
              </div>
            </section>
          </>
        ) : tab === "storage" ? (
          <>
            <div className="am-storage-hero">
              <div>
                <div className="am-storage-big">{formatBytes(totalFileBytes)}</div>
                <div className="am-storage-sub">
                  共 {asNumber(files.totalCount)} 个文件 · 公开 {asNumber(files.publicCount)} · 私享 {asNumber(files.privateCount)}
                </div>
              </div>
              <div className="am-storage-meta">
                <span>24h 内到期 <b>{asNumber(files.expiringSoonCount)}</b></span>
                <span>已过期 <b>{asNumber(files.expiredCount)}</b></span>
                <span>磁盘占用 <b>{asNumber(disk.usagePercent).toFixed(1)}%</b></span>
              </div>
            </div>
            <div className="am-cat-list">
              {categories.map((item) => {
                const category = asString(item.category, "others");
                const bytes = asNumber(item.bytes);
                return (
                  <div className="am-cat-row" key={category}>
                    <span className="am-cat-name">
                      <i style={{ background: "var(--accent)" }} />
                      {CATEGORY_LABEL[category as keyof typeof CATEGORY_LABEL] ?? category}
                    </span>
                    <span className="am-cat-count">{asNumber(item.count)} 个</span>
                    <span className="am-cat-bar">
                      <i style={{ width: `${Math.max(2, (bytes / maxCategoryBytes) * 100)}%`, background: "var(--accent)" }} />
                    </span>
                    <span className="am-cat-size">{formatBytes(bytes)}</span>
                  </div>
                );
              })}
              {!categories.length && <div className="empty-list">暂无文件统计</div>}
            </div>
          </>
        ) : (
          <>
            <section className="am-section">
              <div className="am-section-head">服务器信息<span>只读</span></div>
              <div className="am-info-grid">
                <div className="am-info"><span className="k">主机名</span><span className="v">{asString(system.hostname)}</span></div>
                <div className="am-info"><span className="k">架构</span><span className="v">{asString(system.architecture)}</span></div>
                <div className="am-info"><span className="k">内核 / 版本</span><span className="v">{asString(system.osVersion)} {asString(system.osBuild, "")}</span></div>
                <div className="am-info"><span className="k">PID</span><span className="v">{asNumber(system.pid)}</span></div>
                <div className="am-info"><span className="k">时区</span><span className="v">{asString(system.timezone)}</span></div>
                <div className="am-info"><span className="k">开机时间</span><span className="v">{asString(system.bootTime)}</span></div>
              </div>
            </section>

            <section className="am-section">
              <div className="am-section-head">部署与配置<span>只读</span></div>
              <div className="am-info-grid">
                <div className="am-info"><span className="k">端口</span><span className="v">{asNumber(deployment.port)}</span></div>
                <div className="am-info"><span className="k">Context Path</span><span className="v">{asString(deployment.contextPath, "/")}</span></div>
                <div className="am-info"><span className="k">Profile</span><span className="v">{asString(deployment.profiles, "default")}</span></div>
                <div className="am-info"><span className="k">上传目录</span><span className="v">{asString(deployment.uploadDir)}</span></div>
                <div className="am-info"><span className="k">数据库</span><span className="v">{asString(deployment.database)}</span></div>
                <div className="am-info"><span className="k">单文件上限</span><span className="v">{formatBytes(asNumber(deployment.maxFileSizeBytes))}</span></div>
                <div className="am-info"><span className="k">公开保留</span><span className="v">{asNumber(deployment.publicRetentionDays)} 天</span></div>
                <div className="am-info"><span className="k">私享保留</span><span className="v">{asNumber(deployment.privateRetentionDays)} 天</span></div>
                <div className="am-info"><span className="k">清理任务</span><span className="v">每 {Math.round(asNumber(deployment.cleanupIntervalMs) / 1000)} 秒 / 批 {asNumber(deployment.cleanupBatchSize)}</span></div>
                <div className="am-info"><span className="k">允许类型</span><span className="v">{asNumber(deployment.allowedExtensionCount)} 种</span></div>
              </div>
            </section>

            <section className="am-section">
              <div className="am-section-head">
                进程
                <span>按 CPU 排序 · Top {processes.length}</span>
              </div>
              <table className="am-table">
                <thead>
                  <tr><th>进程名称</th><th>PID</th><th>% CPU</th><th>内存</th></tr>
                </thead>
                <tbody>
                  {processes.map((process, index) => {
                    const name = asString(process.name, "unknown");
                    const key = name.toLowerCase();
                    const color = key.includes("java")
                      ? PROCESS_COLORS.java
                      : key.includes("h2")
                        ? PROCESS_COLORS.h2
                        : key.includes("nginx")
                          ? PROCESS_COLORS.nginx
                          : key.includes("sshd")
                            ? PROCESS_COLORS.sshd
                            : "linear-gradient(135deg,#a1a1aa,#6e6e73)";
                    const Icon = key.includes("java")
                      ? Server
                      : key.includes("h2")
                        ? Database
                        : key.includes("nginx") || key.includes("sshd")
                          ? Terminal
                          : Activity;
                    return (
                      <tr key={`${asNumber(process.pid)}-${index}`}>
                        <td>
                          <div className="proc-name">
                            <span className="proc-ico" style={{ background: color }}>
                              <Icon className="ic" />
                            </span>
                            {name}
                          </div>
                        </td>
                        <td>{asNumber(process.pid)}</td>
                        <td>{asNumber(process.cpuPercent).toFixed(1)}</td>
                        <td>{formatBytes(asNumber(process.memoryBytes))}</td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
              {!processes.length && <div className="empty-list">暂无进程数据</div>}
            </section>

            <div className="am-note">
              <Clock className="ic" size={13} />
              监控数据为实时快照，不写数据库、不保留历史；页面每 5 秒刷新一次。
            </div>
          </>
        )}
      </div>
    </>
  );
}
