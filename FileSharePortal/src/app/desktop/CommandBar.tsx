import { useEffect, useRef, useState } from "react";
import {
  Bird,
  Check,
  Info,
  LogOut,
  Moon,
  Search,
  Settings2,
  Shield,
  SlidersHorizontal,
  Upload,
} from "lucide-react";

interface CommandBarProps {
  userName: string;
  userInitials: string;
  role: "guest" | "admin";
  theme: "light" | "dark";
  onOpenAdminLogin: () => void;
  onLogoutAdmin: () => void;
  onOpenSettings: () => void;
  query: string;
  onGlobalSearch: (value: string) => void;
  onOpenFinder: () => void;
  onOpenUpload: () => void;
  onToggleTheme: () => void;
  onOpenAbout: () => void;
  onOpenControlCenter: () => void;
  controlCenterOpen: boolean;
}

export default function CommandBar({
  userName,
  userInitials,
  role,
  theme,
  onOpenAdminLogin,
  onLogoutAdmin,
  onOpenSettings,
  query,
  onGlobalSearch,
  onOpenFinder,
  onOpenUpload,
  onToggleTheme,
  onOpenAbout,
  onOpenControlCenter,
  controlCenterOpen,
}: CommandBarProps) {
  const [clock, setClock] = useState("");
  const [menuOpen, setMenuOpen] = useState(false);
  const [userMenuOpen, setUserMenuOpen] = useState(false);
  const [menuPosition, setMenuPosition] = useState({ left: 14, top: 54 });
  const brandRef = useRef<HTMLButtonElement | null>(null);
  const searchRef = useRef<HTMLInputElement | null>(null);

  useEffect(() => {
    const update = () => {
      const date = new Date();
      const week = ["周日", "周一", "周二", "周三", "周四", "周五", "周六"];
      setClock(
        `${date.getMonth() + 1}月${date.getDate()}日 ${week[date.getDay()]} ${`${date.getHours()}`.padStart(2, "0")}:${`${date.getMinutes()}`.padStart(2, "0")}`,
      );
    };
    update();
    const timer = window.setInterval(update, 10_000);
    return () => window.clearInterval(timer);
  }, []);

  useEffect(() => {
    const onKeyDown = (event: KeyboardEvent) => {
      if (!(event.metaKey || event.ctrlKey) || event.key.toLowerCase() !== "k") return;
      const target = event.target as HTMLElement | null;
      if (target && (target.tagName === "INPUT" || target.tagName === "TEXTAREA" || target.isContentEditable)) {
        return;
      }
      event.preventDefault();
      searchRef.current?.focus();
      searchRef.current?.select();
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, []);

  useEffect(() => {
    const close = () => {
      setMenuOpen(false);
      setUserMenuOpen(false);
    };
    window.addEventListener("click", close);
    return () => window.removeEventListener("click", close);
  }, []);

  const toggleMenu = () => {
    const rect = brandRef.current?.getBoundingClientRect();
    if (rect) setMenuPosition({ left: rect.left, top: rect.bottom + 6 });
    setMenuOpen((prev) => !prev);
    setUserMenuOpen(false);
  };

  const run = (action: () => void) => {
    setMenuOpen(false);
    setUserMenuOpen(false);
    action();
  };

  return (
    <header className="commandbar">
      <button
        ref={brandRef}
        className={`brand-btn ${menuOpen ? "open" : ""}`}
        onClick={(event) => {
          event.stopPropagation();
          toggleMenu();
        }}
        title="ShareDuck 菜单"
      >
        <span className="brand-logo">
          <Bird className="ic" size={17} />
        </span>
        <span className="brand-word">
          ShareDuck<span className="brand-sub">Workspace</span>
        </span>
      </button>
      <span className="cmd-divider" />
      <label className="global-search">
        <Search className="ic" size={15} />
        <input
          ref={searchRef}
          value={query}
          onChange={(event) => onGlobalSearch(event.target.value)}
          placeholder="搜索文件、用户或命令"
          autoComplete="off"
        />
        <kbd>⌘K</kbd>
      </label>
      <div className="toolbar-spacer" />
      <button className="cmd-upload" onClick={onOpenUpload}>
        <Upload className="ic" size={14} />
        上传
      </button>
      <button
        className="cmd-icon"
        id="cc-btn"
        title="快捷面板"
        aria-label="快捷面板"
        aria-expanded={controlCenterOpen}
        onClick={(event) => {
          event.stopPropagation();
          onOpenControlCenter();
        }}
      >
        <SlidersHorizontal className="ic" size={16} />
      </button>
      <button
        className="cmd-user"
        id="user-btn"
        title="当前身份"
        onClick={(event) => {
          event.stopPropagation();
          setUserMenuOpen((prev) => !prev);
          setMenuOpen(false);
        }}
      >
        <span className="user-avatar">{userInitials}</span>
        <span className="user-name">{userName}</span>
      </button>
      <span className="cmd-clock">{clock}</span>

      {menuOpen && (
        <div
          className="menu-dropdown"
          style={{ left: menuPosition.left, top: menuPosition.top }}
          onClick={(event) => event.stopPropagation()}
        >
          <button className="menu-item" onClick={() => run(onOpenUpload)}>
            <span className="mi-left">
              <span className="mi-check" />
              <span>上传文件…</span>
            </span>
            <span className="menu-shortcut">⌘U</span>
          </button>
          <button className="menu-item" onClick={() => run(onOpenFinder)}>
            <span className="mi-left">
              <span className="mi-check" />
              <span>打开共享空间</span>
            </span>
          </button>
          <div className="menu-sep" />
          <button className="menu-item" onClick={() => run(onToggleTheme)}>
            <span className="mi-left">
              <span className="mi-check">
                {theme === "dark" && <Check className="ic" size={12} />}
              </span>
              <Moon className="ic" size={14} />
              <span>切换深色模式</span>
            </span>
          </button>
          <div className="menu-sep" />
          <button className="menu-item" onClick={() => run(onOpenAbout)}>
            <span className="mi-left">
              <span className="mi-check" />
              <Info className="ic" size={14} />
              <span>关于 ShareDuck</span>
            </span>
          </button>
        </div>
      )}

      {userMenuOpen && (
        <div className="user-menu" onClick={(event) => event.stopPropagation()}>
          <div className="user-menu-head">
            <span className="user-menu-avatar">{userInitials}</span>
            <div>
              <div className="user-menu-name">{userName}</div>
              <div className="user-menu-role">
                {role === "admin" ? "超级管理员 · 管理全部文件与策略" : "普通用户 · 内网免登录"}
              </div>
            </div>
          </div>
          {role === "admin" ? (
            <>
              <button className="user-menu-item" onClick={() => run(onOpenSettings)}>
                <Settings2 className="ic" size={13} />
                管理工作台
              </button>
              <button className="user-menu-item" onClick={() => run(onLogoutAdmin)}>
                <LogOut className="ic" size={13} />
                退出管理员登录
              </button>
            </>
          ) : (
            <button className="user-menu-item" onClick={() => run(onOpenAdminLogin)}>
              <Shield className="ic" size={13} />
              管理员登录…
            </button>
          )}
          <div className="user-menu-sep" />
          <button className="user-menu-item" onClick={() => run(onOpenAbout)}>
            <Info className="ic" size={13} />
            关于 ShareDuck
          </button>
        </div>
      )}
    </header>
  );
}
