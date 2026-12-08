import { useCallback, useEffect, useRef, useState } from "react";
import { HardDrive } from "lucide-react";
import "./desktop.css";
import {
  ADMIN_EXPIRED_EVENT,
  adminLogout,
  adminSession,
  clearAdminToken,
  deleteAdminFile,
  downloadAdminUrl,
  fetchAdminFiles,
  getAdminToken,
  setAdminToken,
  uploadAdminFile,
  type AdminFile,
} from "../lib/adminApi";
import { TYPE_ACCENT } from "../lib/format";
import type { SharedFile, UploadTask } from "../lib/types";
import About from "./About";
import ActivityWindow from "./ActivityWindow";
import AdminLoginOverlay from "./AdminLoginOverlay";
import CommandBar from "./CommandBar";
import ControlCenter from "./ControlCenter";
import Dock from "./Dock";
import Finder, { type FinderCategory } from "./Finder";
import Messages from "./Messages";
import Notifications, { type DesktopNotification } from "./Notifications";
import QuickLook from "./QuickLook";
import SettingsWindow from "./SettingsWindow";
import WindowFrame, { WindowControls } from "./WindowFrame";
import { useDesktopData } from "./useDesktopData";
import { useWindowManager, type WindowName } from "./useWindowManager";

type Theme = "light" | "dark";

interface NotifyOptions {
  title: string;
  body?: string;
  app?: "finder" | "messages" | "activity" | "settings";
}

const THEME_KEY = "shareduck:theme";

function toAdminSharedFile(file: AdminFile): SharedFile {
  const colors = TYPE_ACCENT[file.type] ?? TYPE_ACCENT.others;
  return {
    id: String(file.id),
    name: file.name,
    size: file.size,
    type: file.type,
    uploader: file.uploader,
    uploaderIpAddress: file.uploaderIpAddress,
    uploadedAt: file.uploadedAt ? new Date(file.uploadedAt) : new Date(),
    downloads: file.downloads,
    accent: colors.accent,
    bg: colors.bg,
    downloadUrl: file.downloadUrl,
    previewUrl: file.previewUrl,
    scope: file.scope,
    recipientName: file.recipientName,
    expiresAt: file.expiresAt ? new Date(file.expiresAt) : null,
    adminFile: true,
  };
}

export default function DesktopApp() {
  const { state, open, close, minimize, maximize, focus } = useWindowManager();
  const [theme, setTheme] = useState<Theme>(() => {
    if (typeof window === "undefined") return "light";
    return window.localStorage.getItem(THEME_KEY) === "dark" ? "dark" : "light";
  });
  const [controlCenterOpen, setControlCenterOpen] = useState(false);
  const [finderQuery, setFinderQuery] = useState("");
  const [finderCategory, setFinderCategory] = useState<FinderCategory>("all");
  const [sheetOpen, setSheetOpen] = useState(false);
  const [quicklookFile, setQuicklookFile] = useState<SharedFile | null>(null);
  const [unreadMessages, setUnreadMessages] = useState(0);
  const [notifications, setNotifications] = useState<DesktopNotification[]>([]);
  const [notificationsOn, setNotificationsOn] = useState(true);
  const [role, setRole] = useState<"guest" | "admin">("guest");
  const [adminLoginOpen, setAdminLoginOpen] = useState(false);
  const [adminExpired, setAdminExpired] = useState(false);
  const [adminFiles, setAdminFiles] = useState<SharedFile[]>([]);
  const [adminLoading, setAdminLoading] = useState(false);
  const [adminError, setAdminError] = useState<string | null>(null);
  const [adminUploadTasks, setAdminUploadTasks] = useState<UploadTask[]>([]);
  const notificationsEnabled = useRef(true);
  const notificationTimers = useRef<number[]>([]);

  useEffect(() => {
    notificationsEnabled.current = notificationsOn;
    if (!notificationsOn) setNotifications([]);
  }, [notificationsOn]);

  useEffect(() => {
    window.localStorage.setItem(THEME_KEY, theme);
  }, [theme]);

  useEffect(() => {
    return () => {
      notificationTimers.current.forEach((timer) => window.clearTimeout(timer));
    };
  }, []);

  const pushNotification = useCallback((options: NotifyOptions) => {
    if (!notificationsEnabled.current) return;
    const id = `${Date.now()}-${Math.random().toString(36).slice(2)}`;
    const item: DesktopNotification = {
      id,
      title: options.title,
      body: options.body,
      app: options.app ?? "finder",
      time: "现在",
    };
    setNotifications((prev) => [item, ...prev].slice(0, 3));
    const timer = window.setTimeout(() => {
      setNotifications((prev) => prev.filter((entry) => entry.id !== id));
    }, 6_000);
    notificationTimers.current.push(timer);
  }, []);

  const data = useDesktopData({ notify: pushNotification });

  const pushSimple = useCallback(
    (title: string, body?: string) => pushNotification({ title, body, app: "finder" }),
    [pushNotification],
  );

  const loadAdminFiles = useCallback(async () => {
    setAdminLoading(true);
    try {
      const page = await fetchAdminFiles({ size: 100 });
      setAdminFiles(page.items.map(toAdminSharedFile));
      setAdminError(null);
    } catch (err) {
      setAdminError(err instanceof Error ? err.message : "管理员文件列表加载失败");
    } finally {
      setAdminLoading(false);
    }
  }, []);

  const restoringAdmin = useRef(false);
  useEffect(() => {
    const token = getAdminToken();
    if (!token) return;
    restoringAdmin.current = true;
    adminSession()
      .then(() => {
        setRole("admin");
        void loadAdminFiles();
      })
      .catch(() => {
        if (getAdminToken() === token) clearAdminToken();
      })
      .finally(() => {
        restoringAdmin.current = false;
      });
  }, [loadAdminFiles]);

  useEffect(() => {
    const handleExpired = () => {
      if (restoringAdmin.current) return;
      clearAdminToken();
      setRole("guest");
      close("settings");
      close("activity");
      setAdminExpired(true);
      setAdminLoginOpen(true);
    };
    window.addEventListener(ADMIN_EXPIRED_EVENT, handleExpired);
    return () => window.removeEventListener(ADMIN_EXPIRED_EVENT, handleExpired);
  }, [close]);

  const handleAdminLoginSuccess = useCallback((token: string) => {
    setAdminToken(token);
    setRole("admin");
    setAdminLoginOpen(false);
    setAdminExpired(false);
    void loadAdminFiles();
    open("settings");
    pushNotification({ title: "管理员登录成功", body: "已进入管理员视图", app: "settings" });
  }, [loadAdminFiles, open, pushNotification]);

  const handleAdminLogout = useCallback(async () => {
    try {
      await adminLogout();
    } catch {
      // 会话已失效时也继续清理本地状态。
    }
    clearAdminToken();
    setRole("guest");
    setAdminFiles([]);
    close("settings");
    close("activity");
    setAdminLoginOpen(false);
    pushNotification({ title: "已退出管理员", body: "当前为普通用户视图", app: "finder" });
  }, [close, pushNotification]);

  const adminUpload = useCallback(async (fileList: File[]) => {
    const accepted = fileList.filter((file) => file.size > 0);
    if (!accepted.length) return;
    const tasks: UploadTask[] = accepted.map((file) => ({
      id: `${Date.now()}-${Math.random().toString(36).slice(2)}`,
      name: file.name,
      size: file.size,
      progress: 0,
      status: "uploading",
    }));
    setAdminUploadTasks((prev) => [...tasks, ...prev]);
    await Promise.all(
      accepted.map(async (file, index) => {
        const task = tasks[index];
        try {
          await uploadAdminFile(file, (progress) => {
            setAdminUploadTasks((prev) =>
              prev.map((item) => (item.id === task.id ? { ...item, progress } : item)),
            );
          });
          setAdminUploadTasks((prev) =>
            prev.map((item) =>
              item.id === task.id ? { ...item, progress: 100, status: "done" } : item,
            ),
          );
          pushNotification({ title: "上传完成", body: file.name, app: "settings" });
        } catch (err) {
          setAdminUploadTasks((prev) =>
            prev.map((item) =>
              item.id === task.id
                ? { ...item, status: "error", error: err instanceof Error ? err.message : "上传失败" }
                : item,
            ),
          );
          pushNotification({
            title: "上传失败",
            body: `${file.name}：${err instanceof Error ? err.message : "未知错误"}`,
            app: "settings",
          });
        }
      }),
    );
    await loadAdminFiles();
    window.setTimeout(() => {
      setAdminUploadTasks((prev) => prev.filter((task) => !tasks.some((done) => done.id === task.id)));
    }, 2_500);
  }, [loadAdminFiles, pushNotification]);

  const adminRemoveFile = useCallback(async (file: SharedFile) => {
    await deleteAdminFile(Number(file.id));
    setAdminFiles((prev) => prev.filter((item) => item.id !== file.id));
    pushNotification({ title: "已删除文件", body: file.name, app: "settings" });
    await loadAdminFiles();
  }, [loadAdminFiles, pushNotification]);

  const adminBatchDownload = useCallback(async (files: SharedFile[]) => {
    for (const file of files) {
      try {
        await downloadAdminUrl(file.downloadUrl, file.name);
      } catch (err) {
        pushNotification({
          title: "下载失败",
          body: `${file.name}：${err instanceof Error ? err.message : "未知错误"}`,
          app: "settings",
        });
      }
    }
  }, [pushNotification]);

  const openFinder = useCallback(() => {
    open("finder");
    setControlCenterOpen(false);
  }, [open]);

  const openUpload = useCallback(() => {
    openFinder();
    setSheetOpen(true);
  }, [openFinder]);

  const openQuickLook = useCallback((file: SharedFile) => {
    setQuicklookFile(file);
    open("quicklook");
  }, [open]);

  const closeQuickLook = useCallback(() => {
    close("quicklook");
    setQuicklookFile(null);
  }, [close]);

  const closeFinder = useCallback(() => {
    close("finder");
    setSheetOpen(false);
  }, [close]);

  useEffect(() => {
    if (!quicklookFile || quicklookFile.transient) return;
    const exists = quicklookFile.adminFile
      ? adminFiles.some((file) => file.id === quicklookFile.id)
      : data.files.some((file) => file.id === quicklookFile.id);
    if (!exists) {
      setQuicklookFile(null);
      close("quicklook");
    }
  }, [adminFiles, close, data.files, quicklookFile]);

  useEffect(() => {
    if (!controlCenterOpen) return;
    const closeOnOutside = (event: MouseEvent) => {
      const target = event.target as HTMLElement | null;
      if (!target) return;
      if (target.closest("#control-center") || target.closest("#cc-btn")) return;
      setControlCenterOpen(false);
    };
    window.addEventListener("click", closeOnOutside);
    return () => window.removeEventListener("click", closeOnOutside);
  }, [controlCenterOpen]);

  const toggleTheme = useCallback(() => {
    setTheme((prev) => (prev === "dark" ? "light" : "dark"));
  }, []);

  useEffect(() => {
    const onKeyDown = (event: KeyboardEvent) => {
      if (!(event.metaKey || event.ctrlKey) || event.key.toLowerCase() !== "u") return;
      const target = event.target as HTMLElement | null;
      if (target && (target.tagName === "INPUT" || target.tagName === "TEXTAREA" || target.isContentEditable)) {
        return;
      }
      event.preventDefault();
      openUpload();
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [openUpload]);

  const controlsFor = (name: WindowName, canMaximize = true, closeOverride?: () => void) => (
    <WindowControls
      onClose={closeOverride ?? (() => close(name))}
      onMinimize={() => minimize(name)}
      onMaximize={() => maximize(name)}
      canMaximize={canMaximize}
    />
  );

  const handleGlobalSearch = (value: string) => {
    setFinderQuery(value);
    setFinderCategory("all");
    openFinder();
  };

  const handleQuickLookDelete = async (file: SharedFile) => {
    if (!window.confirm(`确定删除文件「${file.name}」？删除后所有人都无法再访问。`)) return;
    try {
      await data.removeFile(file);
      closeQuickLook();
    } catch (error) {
      pushSimple("删除失败", error instanceof Error ? error.message : "未知错误");
    }
  };

  const windows = state.windows;
  const openWindows = (Object.keys(windows) as WindowName[]).filter(
    (name) => windows[name].open,
  );
  const onlineCount = data.users.filter((user) => user.status === "active").length;
  const isAdmin = role === "admin";
  const userName = isAdmin ? "超级管理员" : data.currentUser?.name ?? "访客";
  const userInitials = isAdmin ? "管" : data.currentUser?.initials ?? "访";
  const finderFiles = isAdmin ? adminFiles : data.files;
  const finderLoading = isAdmin ? adminLoading : data.loading;
  const finderError = isAdmin ? adminError : data.error;
  const finderTasks = isAdmin ? adminUploadTasks : data.uploadTasks;
  const finderUpload = isAdmin ? adminUpload : data.upload;
  const finderRemove = isAdmin ? adminRemoveFile : data.removeFile;
  const finderBatch = isAdmin ? adminBatchDownload : data.batchDownload;
  const finderOwn = isAdmin ? () => true : data.isOwnFile;

  return (
    <div className={`sd-desktop ${theme === "dark" ? "dark" : ""} ${isAdmin ? "role-admin" : "role-guest"}`}>
      <div className="wallpaper" aria-hidden="true" />

      <CommandBar
        userName={userName}
        userInitials={userInitials}
        role={role}
        theme={theme}
        onOpenAdminLogin={() => {
          setAdminExpired(false);
          setAdminLoginOpen(true);
        }}
        onLogoutAdmin={() => void handleAdminLogout()}
        onOpenSettings={() => open("settings")}
        query={finderQuery}
        onGlobalSearch={handleGlobalSearch}
        onOpenFinder={openFinder}
        onOpenUpload={openUpload}
        onToggleTheme={toggleTheme}
        onOpenAbout={() => open("about")}
        onOpenControlCenter={() => setControlCenterOpen((prev) => !prev)}
        controlCenterOpen={controlCenterOpen}
      />

      {controlCenterOpen && (
        <ControlCenter
          theme={theme}
          role={role}
          notifications={notificationsOn}
          files={isAdmin ? adminFiles : data.files}
          onlineCount={onlineCount}
          onToggleTheme={toggleTheme}
          onToggleNotifications={() => setNotificationsOn((prev) => !prev)}
          onOpenActivity={() => {
            setControlCenterOpen(false);
            open("activity");
          }}
          onOpenSettings={() => {
            setControlCenterOpen(false);
            open("settings");
          }}
        />
      )}

      <button className="desktop-icon" id="desktop-share" onClick={openFinder} title="打开共享空间">
        <span className="desktop-drive">
          <HardDrive className="ic" size={28} />
        </span>
        <span>共享空间</span>
      </button>
      <div className="desktop-note">桌面工作台 · ShareDuck</div>

      <WindowFrame
        name="finder"
        className="finder-window"
        title="文件共享"
        state={windows.finder}
        active={state.active === "finder"}
        onFocus={() => focus("finder")}
      >
        <Finder
          controls={controlsFor("finder", true, closeFinder)}
          files={finderFiles}
          currentUser={data.currentUser}
          onlineCount={onlineCount}
          loading={finderLoading}
          error={finderError}
          uploadTasks={finderTasks}
          isOwnFile={finderOwn}
          adminMode={isAdmin}
          query={finderQuery}
          category={finderCategory}
          sheetOpen={sheetOpen}
          onQueryChange={setFinderQuery}
          onCategoryChange={setFinderCategory}
          onOpenSheet={() => setSheetOpen(true)}
          onCloseSheet={() => setSheetOpen(false)}
          onUpload={finderUpload}
          onRemoveFile={finderRemove}
          onBatchDownload={finderBatch}
          onQuickLook={openQuickLook}
          onNotify={pushSimple}
        />
      </WindowFrame>

      <WindowFrame
        name="messages"
        className="messages-window"
        title="私享消息"
        state={windows.messages}
        active={state.active === "messages"}
        onFocus={() => focus("messages")}
      >
        <Messages
          controls={controlsFor("messages")}
          users={data.users}
          currentUser={data.currentUser}
          onOpenQuickLook={openQuickLook}
          onRefreshUsers={data.refreshUsers}
          onUnreadChange={setUnreadMessages}
          onNotify={(title, body) =>
            pushNotification({ title, body, app: "messages" })
          }
        />
      </WindowFrame>

      <WindowFrame
        name="activity"
        className="activity-window"
        title="运行状态"
        state={windows.activity}
        active={state.active === "activity"}
        onFocus={() => focus("activity")}
      >
        {isAdmin && windows.activity.open && <ActivityWindow controls={controlsFor("activity")} />}
      </WindowFrame>

      <WindowFrame
        name="settings"
        className="settings-window"
        title="管理工作台"
        state={windows.settings}
        active={state.active === "settings"}
        onFocus={() => focus("settings")}
      >
        {isAdmin && windows.settings.open && (
          <SettingsWindow
            controls={controlsFor("settings")}
            onOpenActivity={() => open("activity")}
            onLogout={() => void handleAdminLogout()}
            onNotify={(title, body) => pushNotification({ title, body, app: "settings" })}
          />
        )}
      </WindowFrame>

      <WindowFrame
        name="quicklook"
        className="quicklook-window"
        title="快速预览"
        state={windows.quicklook}
        active={state.active === "quicklook"}
        canMaximize={false}
        onFocus={() => focus("quicklook")}
      >
        <QuickLook
          controls={controlsFor("quicklook", false, closeQuickLook)}
          file={quicklookFile}
          isOwn={quicklookFile ? data.isOwnFile(quicklookFile) : false}
          onDownload={(file) => {
            if (file.adminFile) {
              void downloadAdminUrl(file.downloadUrl, file.name).catch((err) =>
                pushSimple("下载失败", err instanceof Error ? err.message : "未知错误"),
              );
              return;
            }
            const link = document.createElement("a");
            link.href = file.downloadUrl;
            document.body.appendChild(link);
            link.click();
            link.remove();
          }}
          onDelete={handleQuickLookDelete}
        />
      </WindowFrame>

      <WindowFrame
        name="about"
        className="about-window"
        title="关于本应用"
        state={windows.about}
        active={state.active === "about"}
        canMaximize={false}
        onFocus={() => focus("about")}
      >
        <About controls={controlsFor("about", false)} />
      </WindowFrame>

      <Dock
        openWindows={openWindows}
        activeWindow={state.active}
        showMessages
        showAdmin={isAdmin}
        unreadCount={unreadMessages}
        onOpenFinder={openFinder}
        onOpenMessages={() => open("messages")}
        onOpenActivity={() => open("activity")}
        onOpenSettings={() => open("settings")}
        onTrash={() =>
          pushNotification({
            title: "废纸篓为空",
            body: "当前版本不提供回收站，删除即永久删除。",
            app: "finder",
          })
        }
      />

      <Notifications
        items={notifications}
        onDismiss={(id) => setNotifications((prev) => prev.filter((item) => item.id !== id))}
      />

      <AdminLoginOverlay
        open={adminLoginOpen}
        expired={adminExpired}
        onClose={() => setAdminLoginOpen(false)}
        onSuccess={handleAdminLoginSuccess}
      />
    </div>
  );
}
