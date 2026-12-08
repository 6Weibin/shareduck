import { useEffect, useState } from "react";
import { Activity, Bell, HardDrive, Moon, Settings2 } from "lucide-react";
import { formatBytes } from "../lib/format";
import type { SharedFile } from "../lib/types";

interface ControlCenterProps {
  theme: "light" | "dark";
  role: "guest" | "admin";
  notifications: boolean;
  files: SharedFile[];
  onlineCount: number;
  onToggleTheme: () => void;
  onToggleNotifications: () => void;
  onOpenActivity: () => void;
  onOpenSettings: () => void;
}

export default function ControlCenter({
  theme,
  role,
  notifications,
  files,
  onlineCount,
  onToggleTheme,
  onToggleNotifications,
  onOpenActivity,
  onOpenSettings,
}: ControlCenterProps) {
  const [serviceOk, setServiceOk] = useState<boolean | null>(null);

  useEffect(() => {
    let cancelled = false;
    fetch("/api/health")
      .then((response) => {
        if (!cancelled) setServiceOk(response.ok);
      })
      .catch(() => {
        if (!cancelled) setServiceOk(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  const totalSize = files.reduce((sum, file) => sum + file.size, 0);

  return (
    <div className="control-center" id="control-center">
      <div className="cc-grid">
        <div className="cc-module cc-wide">
          <div className="cc-row">
            <span className="cc-ic cc-service">
              <Activity className="ic" size={17} />
            </span>
            <div className="cc-text">
              <b>ShareDuck 服务</b>
              <small>
                {serviceOk === null ? "检测中…" : serviceOk ? "运行正常" : "无法连接服务"} · 在线 {onlineCount} 人
              </small>
            </div>
            <span className="cc-state">
              <i style={serviceOk === false ? { background: "#ff3b30", boxShadow: "0 0 7px rgba(255,59,48,.6)" } : undefined} />
              {serviceOk === null ? "…" : serviceOk ? "正常" : "异常"}
            </span>
          </div>
          <div className="cc-row">
            <span className="cc-ic cc-storage">
              <HardDrive className="ic" size={17} />
            </span>
            <div className="cc-text">
              <b>共享空间</b>
              <small>
                {files.length} 个文件 · {formatBytes(totalSize)}
              </small>
            </div>
          </div>
        </div>

        <div className="cc-module cc-theme">
          <div className="cc-theme-head">
            <span className="cc-ic cc-moon">
              <Moon className="ic" size={17} />
            </span>
            <span>外观</span>
          </div>
          <button
            className={`switch ${theme === "dark" ? "on" : ""}`}
            onClick={onToggleTheme}
            aria-label="深色模式"
          />
        </div>

        <div className="cc-module cc-theme">
          <div className="cc-theme-head">
            <span className="cc-ic cc-notify">
              <Bell className="ic" size={17} />
            </span>
            <span>通知</span>
          </div>
          <button
            className={`switch ${notifications ? "on" : ""}`}
            onClick={onToggleNotifications}
            aria-label="通知"
          />
        </div>

        {role === "admin" && (
          <div className="cc-module cc-actions">
            <button className="cc-action" onClick={onOpenActivity}>
              <Activity className="ic" size={14} />
              运行状态
            </button>
            <button className="cc-action" onClick={onOpenSettings}>
              <Settings2 className="ic" size={14} />
              管理工作台
            </button>
          </div>
        )}
      </div>
    </div>
  );
}
