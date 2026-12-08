import { Activity, Folder, MessageCircle, Settings } from "lucide-react";

export interface DesktopNotification {
  id: string;
  title: string;
  body?: string;
  app: "finder" | "messages" | "activity" | "settings";
  time: string;
}

interface NotificationsProps {
  items: DesktopNotification[];
  onDismiss: (id: string) => void;
}

const APP_META = {
  finder: { name: "文件共享", Icon: Folder },
  messages: { name: "私享消息", Icon: MessageCircle },
  activity: { name: "运行状态", Icon: Activity },
  settings: { name: "管理工作台", Icon: Settings },
};

export default function Notifications({ items, onDismiss }: NotificationsProps) {
  if (!items.length) return null;
  return (
    <div className="notification-root" id="notification-root">
      {items.map((item) => {
        const meta = APP_META[item.app];
        const Icon = meta.Icon;
        return (
          <div
            className="notification"
            key={item.id}
            onClick={() => onDismiss(item.id)}
            role="button"
            tabIndex={0}
          >
            <span className={`n-icon ${item.app}`}>
              <Icon className="ic" size={18} />
            </span>
            <div className="n-main">
              <div className="n-top">
                <span className="n-app">{meta.name}</span>
                <span className="n-time">{item.time}</span>
              </div>
              <div className="n-title">{item.title}</div>
              {item.body && <div className="n-body">{item.body}</div>}
            </div>
          </div>
        );
      })}
    </div>
  );
}
