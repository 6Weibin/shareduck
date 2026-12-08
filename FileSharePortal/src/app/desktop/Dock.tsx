import type { ReactNode } from "react";
import { Activity, Folder, MessageCircle, Settings, Trash2 } from "lucide-react";
import type { WindowName } from "./useWindowManager";

interface DockProps {
  openWindows: WindowName[];
  activeWindow: WindowName | null;
  showMessages: boolean;
  showAdmin: boolean;
  unreadCount: number;
  onOpenFinder: () => void;
  onOpenMessages: () => void;
  onOpenActivity: () => void;
  onOpenSettings: () => void;
  onTrash: () => void;
}

export default function Dock({
  openWindows,
  activeWindow,
  showMessages,
  showAdmin,
  unreadCount,
  onOpenFinder,
  onOpenMessages,
  onOpenActivity,
  onOpenSettings,
  onTrash,
}: DockProps) {
  const item = (
    name: WindowName,
    label: string,
    icon: ReactNode,
    iconClass: string,
    onClick: () => void,
    badge?: number,
  ) => (
    <button
      key={name}
      className={`dock-item ${openWindows.includes(name) ? "open" : ""} ${activeWindow === name ? "active" : ""}`}
      data-app={name}
      onClick={onClick}
      aria-label={label}
    >
      <span className={`dock-icon ${iconClass}`}>{icon}</span>
      <span className="dock-label">{label}</span>
      <span className="dock-dot" />
      {!!badge && <span className="dock-badge">{badge > 99 ? "99+" : badge}</span>}
    </button>
  );

  return (
    <nav className="dock" id="dock">
      {item("finder", "文件共享", <Folder className="ic" size={26} />, "icon-finder", onOpenFinder)}
      {showMessages &&
        item(
          "messages",
          "私享消息",
          <MessageCircle className="ic" size={26} />,
          "icon-messages",
          onOpenMessages,
          unreadCount,
        )}
      {showAdmin &&
        item("activity", "运行状态", <Activity className="ic" size={26} />, "icon-activity", onOpenActivity)}
      {showAdmin &&
        item("settings", "管理工作台", <Settings className="ic" size={26} />, "icon-settings", onOpenSettings)}
      <div className="dock-sep" />
      <button className="dock-item" data-app="trash" onClick={onTrash} aria-label="废纸篓">
        <span className="dock-icon icon-trash">
          <Trash2 className="ic" size={24} />
        </span>
        <span className="dock-label">废纸篓</span>
        <span className="dock-dot" />
      </button>
    </nav>
  );
}
