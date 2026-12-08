import { useCallback, useEffect, useMemo, useState, type ReactNode } from "react";
import {
  Activity,
  FileText,
  Info,
  Plus,
  Shield,
  Trash2,
  Users,
  X,
} from "lucide-react";
import {
  addAdminBlacklist,
  adminChangePassword,
  fetchAdminBlacklist,
  fetchAdminSettings,
  fetchAdminUsers,
  removeAdminBlacklist,
  saveAdminFileTypes,
  saveAdminInactiveDays,
  type AdminBlacklistEntry,
  type AdminSettings,
  type AdminUser,
} from "../lib/adminApi";
import { formatBytes } from "../lib/format";

type SettingsTab = "files" | "users" | "security";

interface SettingsWindowProps {
  controls: ReactNode;
  onOpenActivity: () => void;
  onLogout: () => void;
  onNotify: (title: string, body?: string) => void;
}

const INACTIVE_PRESETS = [7, 15, 30, 90];

export default function SettingsWindow({
  controls,
  onOpenActivity,
  onLogout,
  onNotify,
}: SettingsWindowProps) {
  const [tab, setTab] = useState<SettingsTab>("files");
  const [settings, setSettings] = useState<AdminSettings | null>(null);
  const [users, setUsers] = useState<AdminUser[]>([]);
  const [blacklist, setBlacklist] = useState<AdminBlacklistEntry[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [extensions, setExtensions] = useState<string[]>([]);
  const [newExtension, setNewExtension] = useState("");
  const [savingExtensions, setSavingExtensions] = useState(false);
  const [extensionsError, setExtensionsError] = useState("");

  const [inactiveDraft, setInactiveDraft] = useState(15);
  const [savingInactive, setSavingInactive] = useState(false);

  const [blacklistIp, setBlacklistIp] = useState("");
  const [blacklistReason, setBlacklistReason] = useState("");
  const [addingBlacklist, setAddingBlacklist] = useState(false);
  const [blacklistError, setBlacklistError] = useState("");

  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [savingPassword, setSavingPassword] = useState(false);
  const [passwordMessage, setPasswordMessage] = useState("");
  const [passwordError, setPasswordError] = useState("");

  const loadAll = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [nextSettings, nextUsers, nextBlacklist] = await Promise.all([
        fetchAdminSettings(),
        fetchAdminUsers(),
        fetchAdminBlacklist(),
      ]);
      setSettings(nextSettings);
      setExtensions(nextSettings.allowedExtensions);
      setInactiveDraft(nextSettings.inactiveDays);
      setUsers(nextUsers);
      setBlacklist(nextBlacklist);
    } catch (err) {
      setError(err instanceof Error ? err.message : "管理数据加载失败");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadAll();
  }, [loadAll]);

  const refreshUsersAndBlacklist = useCallback(async () => {
    const [nextUsers, nextBlacklist] = await Promise.all([fetchAdminUsers(), fetchAdminBlacklist()]);
    setUsers(nextUsers);
    setBlacklist(nextBlacklist);
  }, []);

  const extensionsDirty = useMemo(() => {
    if (!settings) return false;
    if (extensions.length !== settings.allowedExtensions.length) return true;
    return extensions.some((item, index) => item !== settings.allowedExtensions[index]);
  }, [extensions, settings]);

  const addExtension = () => {
    const value = newExtension.trim().toLowerCase().replace(/^\./, "");
    if (!value) return;
    if (!/^[a-z0-9]{1,16}$/.test(value)) {
      setExtensionsError("扩展名只能包含 1–16 位字母或数字");
      return;
    }
    if (extensions.includes(value)) {
      setExtensionsError("该类型已存在");
      return;
    }
    setExtensions((prev) => [...prev, value]);
    setNewExtension("");
    setExtensionsError("");
  };

  const removeExtension = (value: string) => {
    if (extensions.length <= 1) {
      setExtensionsError("至少保留一种文件类型");
      return;
    }
    setExtensions((prev) => prev.filter((item) => item !== value));
    setExtensionsError("");
  };

  const saveExtensions = async () => {
    setSavingExtensions(true);
    setExtensionsError("");
    try {
      const next = await saveAdminFileTypes(extensions);
      setSettings(next);
      setExtensions(next.allowedExtensions);
      onNotify("文件策略已保存", `当前允许 ${next.extensionCount} 种文件类型`);
    } catch (err) {
      setExtensionsError(err instanceof Error ? err.message : "保存失败");
    } finally {
      setSavingExtensions(false);
    }
  };

  const saveInactive = async () => {
    setSavingInactive(true);
    try {
      const next = await saveAdminInactiveDays(inactiveDraft);
      setSettings(next);
      setInactiveDraft(next.inactiveDays);
      onNotify("用户策略已保存", `超过 ${next.inactiveDays} 天未活动的用户将从列表移除`);
    } catch (err) {
      onNotify("保存失败", err instanceof Error ? err.message : "未知错误");
    } finally {
      setSavingInactive(false);
    }
  };

  const submitBlacklist = async () => {
    if (!blacklistIp.trim()) {
      setBlacklistError("请输入 IP 地址");
      return;
    }
    setAddingBlacklist(true);
    setBlacklistError("");
    try {
      await addAdminBlacklist(blacklistIp.trim(), blacklistReason.trim());
      setBlacklistIp("");
      setBlacklistReason("");
      await refreshUsersAndBlacklist();
      onNotify("已加入黑名单", "该 IP 的后续请求与聊天连接已被阻断");
    } catch (err) {
      setBlacklistError(err instanceof Error ? err.message : "添加失败");
    } finally {
      setAddingBlacklist(false);
    }
  };

  const blacklistUser = async (user: AdminUser) => {
    if (!window.confirm(`确定拉黑 ${user.ipAddress}？该 IP 将无法访问系统。`)) return;
    try {
      await addAdminBlacklist(user.ipAddress, "管理员从用户列表拉黑");
      await refreshUsersAndBlacklist();
      onNotify("已加入黑名单", user.ipAddress);
    } catch (err) {
      onNotify("拉黑失败", err instanceof Error ? err.message : "未知错误");
    }
  };

  const removeBlacklist = async (entry: AdminBlacklistEntry) => {
    try {
      await removeAdminBlacklist(entry.id);
      await refreshUsersAndBlacklist();
      onNotify("已移出黑名单", entry.ipAddress);
    } catch (err) {
      onNotify("操作失败", err instanceof Error ? err.message : "未知错误");
    }
  };

  const submitPassword = async () => {
    setPasswordMessage("");
    setPasswordError("");
    if (newPassword !== confirmPassword) {
      setPasswordError("两次输入的新密码不一致");
      return;
    }
    setSavingPassword(true);
    try {
      await adminChangePassword(currentPassword, newPassword);
      setCurrentPassword("");
      setNewPassword("");
      setConfirmPassword("");
      setPasswordMessage("密码已更新，其他管理会话已失效");
      onNotify("密码已更新", "其他管理会话已失效");
    } catch (err) {
      setPasswordError(err instanceof Error ? err.message : "修改失败");
    } finally {
      setSavingPassword(false);
    }
  };

  const tabButton = (key: SettingsTab, label: string, Icon: typeof FileText) => (
    <button
      className={`sidebar-item ${tab === key ? "active" : ""}`}
      onClick={() => setTab(key)}
    >
      <Icon className="ic" size={16} />
      <span>{label}</span>
    </button>
  );

  return (
    <>
      <div className="window-toolbar window-drag" data-drag-handle>
        {controls}
        <div className="window-title">管理工作台</div>
        <div className="toolbar-spacer" />
        <button className="icon-btn" title="运行状态" onClick={onOpenActivity}>
          <Activity className="ic" size={16} />
        </button>
      </div>

      <div className="settings-body">
        <aside className="sidebar settings-sidebar">
          <div className="settings-profile">
            <span className="settings-avatar">管</span>
            <div>
              <b>超级管理员</b>
              <small>本机管理员</small>
            </div>
          </div>
          <div className="sidebar-section">控制台</div>
          {tabButton("files", "文件策略", FileText)}
          {tabButton("users", "用户与访问", Users)}
          {tabButton("security", "管理员安全", Shield)}
          <div className="sidebar-section">工具</div>
          <button className="sidebar-item" onClick={onOpenActivity}>
            <Activity className="ic" size={16} />
            <span>运行状态</span>
          </button>
        </aside>

        <main className="settings-content">
          {loading ? (
            <div className="empty-list">正在加载管理数据…</div>
          ) : error ? (
            <div className="empty-list">
              {error}
              <button className="btn-link" onClick={() => void loadAll()}>
                重试
              </button>
            </div>
          ) : tab === "files" ? (
            <>
              <h2 className="settings-title">文件策略</h2>
              <p className="settings-desc">控制哪些文件可以进入共享空间，以及文件会保留多久。</p>

              <div className="settings-group">
                <div className="settings-row">
                  <div>
                    <div className="k">允许上传的类型</div>
                    <div className="d">对公开上传、私享发送、管理员上传统一生效</div>
                  </div>
                  <span className="v">{extensions.length} 种</span>
                </div>
                <div className="chip-row">
                  {extensions.map((extension) => (
                    <span className="ext-chip-edit" key={extension}>
                      .{extension}
                      <button onClick={() => removeExtension(extension)} title={`移除 .${extension}`}>
                        <X size={10} />
                      </button>
                    </span>
                  ))}
                </div>
                <div className="inline-form">
                  <input
                    className="text-input"
                    value={newExtension}
                    onChange={(event) => setNewExtension(event.target.value)}
                    onKeyDown={(event) => {
                      if (event.key === "Enter") {
                        event.preventDefault();
                        addExtension();
                      }
                    }}
                    placeholder="输入扩展名，如 pdf"
                  />
                  <button className="btn-ghost" onClick={addExtension}>
                    <Plus className="ic" size={12} />
                    添加
                  </button>
                </div>
              </div>

              {extensionsError && <div className="settings-feedback error">{extensionsError}</div>}

              <div className="settings-group">
                <div className="settings-row">
                  <span className="k">公开文件保留</span>
                  <span className="v">{settings?.publicRetentionDays ?? 0} 天</span>
                </div>
                <div className="settings-row">
                  <span className="k">私享文件保留</span>
                  <span className="v">{settings?.privateRetentionDays ?? 0} 天</span>
                </div>
                <div className="settings-row">
                  <span className="k">单文件上限</span>
                  <span className="v">{formatBytes(settings?.maxFileSizeBytes ?? 0)}</span>
                </div>
              </div>

              <div className="settings-actions">
                <button
                  className="btn-ghost"
                  onClick={() => {
                    if (settings) {
                      setExtensions(settings.defaultExtensions);
                      setExtensionsError("");
                    }
                  }}
                >
                  恢复默认
                </button>
                <button
                  className="btn-accent"
                  disabled={!extensionsDirty || savingExtensions}
                  onClick={() => void saveExtensions()}
                >
                  {savingExtensions ? "保存中…" : "保存"}
                </button>
              </div>
            </>
          ) : tab === "users" ? (
            <>
              <h2 className="settings-title">用户与访问</h2>
              <p className="settings-desc">调整不活跃用户清理周期，管理 IP 黑名单。</p>

              <div className="settings-group">
                <div className="settings-row">
                  <div>
                    <div className="k">不活跃用户有效期</div>
                    <div className="d">超过 N 天未活动的用户从列表移除；再次访问会自动恢复</div>
                  </div>
                  <div className="stepper">
                    <button onClick={() => setInactiveDraft((prev) => Math.max(1, prev - 1))}>−</button>
                    <input
                      value={inactiveDraft}
                      onChange={(event) => {
                        const value = Number.parseInt(event.target.value, 10);
                        if (!Number.isNaN(value)) {
                          setInactiveDraft(Math.max(1, Math.min(365, value)));
                        }
                      }}
                    />
                    <button onClick={() => setInactiveDraft((prev) => Math.min(365, prev + 1))}>+</button>
                  </div>
                </div>
                <div className="chip-row">
                  {INACTIVE_PRESETS.map((days) => (
                    <button
                      key={days}
                      className={`ext-chip ${inactiveDraft === days ? "active" : ""}`}
                      onClick={() => setInactiveDraft(days)}
                    >
                      {days} 天
                    </button>
                  ))}
                </div>
              </div>
              <div className="settings-actions">
                <button
                  className="btn-accent"
                  disabled={savingInactive || settings?.inactiveDays === inactiveDraft}
                  onClick={() => void saveInactive()}
                >
                  {savingInactive ? "保存中…" : "保存"}
                </button>
              </div>

              <div className="settings-group">
                <div className="settings-row">
                  <div>
                    <div className="k">IP 黑名单</div>
                    <div className="d">黑名单按 IP 生效，同一出口 IP 下的所有用户都会受影响</div>
                  </div>
                  <span className="v">{blacklist.length} 条</span>
                </div>
                <div className="inline-form blacklist-form">
                  <input
                    className="text-input"
                    value={blacklistIp}
                    onChange={(event) => setBlacklistIp(event.target.value)}
                    placeholder="IP 地址"
                    style={{ maxWidth: 150 }}
                  />
                  <input
                    className="text-input"
                    value={blacklistReason}
                    onChange={(event) => setBlacklistReason(event.target.value)}
                    placeholder="原因（选填）"
                  />
                  <button
                    className="btn-ghost"
                    disabled={addingBlacklist}
                    onClick={() => void submitBlacklist()}
                  >
                    {addingBlacklist ? "添加中…" : "拉黑"}
                  </button>
                </div>
                {blacklistError && <div className="settings-feedback error">{blacklistError}</div>}
                {blacklist.map((entry) => (
                  <div className="list-row" key={entry.id}>
                    <div className="lr-main">
                      <div className="lr-title">{entry.ipAddress}</div>
                      <div className="lr-sub">{entry.reason || "未填写原因"}</div>
                    </div>
                    <button className="remove-btn" onClick={() => void removeBlacklist(entry)}>
                      移出
                    </button>
                  </div>
                ))}
                {!blacklist.length && <div className="empty-list">暂无黑名单记录</div>}
              </div>

              <div className="settings-group">
                <div className="settings-row">
                  <span className="k">用户列表</span>
                  <span className="v">{users.length} 人</span>
                </div>
                {users.map((user) => (
                  <div className="list-row" key={user.id}>
                    <span
                      className="settings-avatar"
                      style={{ width: 28, height: 28, fontSize: 10 }}
                    >
                      {user.displayName.slice(0, 1)}
                    </span>
                    <div className="lr-main">
                      <div className="lr-title">
                        {user.displayName}
                        {user.online && <i className="online-dot" style={{ marginLeft: 6 }} />}
                      </div>
                      <div className="lr-sub">
                        {user.ipAddress} · {user.fileCount} 个文件 · {user.online ? "在线" : "离线"}
                      </div>
                    </div>
                    {user.blacklisted ? (
                      <span className="blacklist-tag">已拉黑</span>
                    ) : (
                      <button className="remove-btn" onClick={() => void blacklistUser(user)}>
                        拉黑
                      </button>
                    )}
                  </div>
                ))}
              </div>

              <div className="settings-note">
                <Info className="ic" size={13} />
                黑名单用户的已有文件和历史消息不会被自动删除；需要时请在文件管理中单独处理。
              </div>
            </>
          ) : (
            <>
              <h2 className="settings-title">管理员安全</h2>
              <p className="settings-desc">修改管理密码，查看当前会话策略。</p>

              <div className="settings-group">
                <div className="settings-row">
                  <div>
                    <div className="k">修改密码</div>
                    <div className="d">新密码需 8–64 位，并同时包含字母和数字</div>
                  </div>
                </div>
                <div className="password-grid">
                  <div>
                    <label>当前密码</label>
                    <input
                      className="text-input"
                      type="password"
                      value={currentPassword}
                      onChange={(event) => setCurrentPassword(event.target.value)}
                    />
                  </div>
                  <div>
                    <label>新密码</label>
                    <input
                      className="text-input"
                      type="password"
                      value={newPassword}
                      onChange={(event) => setNewPassword(event.target.value)}
                    />
                  </div>
                  <div>
                    <label>确认新密码</label>
                    <input
                      className="text-input"
                      type="password"
                      value={confirmPassword}
                      onChange={(event) => setConfirmPassword(event.target.value)}
                    />
                  </div>
                </div>
                {passwordError && <div className="settings-feedback error">{passwordError}</div>}
                {passwordMessage && <div className="settings-feedback success">{passwordMessage}</div>}
                <div className="settings-actions" style={{ padding: "0 13px 13px" }}>
                  <button
                    className="btn-accent"
                    disabled={savingPassword}
                    onClick={() => void submitPassword()}
                  >
                    {savingPassword ? "保存中…" : "更新密码"}
                  </button>
                </div>
              </div>

              <div className="settings-group">
                <div className="settings-row">
                  <span className="k">会话空闲超时</span>
                  <span className="v">2 小时</span>
                </div>
                <div className="settings-row">
                  <span className="k">会话绝对超时</span>
                  <span className="v">12 小时</span>
                </div>
                <div className="settings-row">
                  <span className="k">管理员入口</span>
                  <span className="v">桌面身份菜单</span>
                </div>
              </div>

              <div className="settings-actions">
                <button className="btn-ghost" onClick={onLogout}>
                  <Trash2 className="ic" size={13} />
                  退出管理员登录
                </button>
              </div>
            </>
          )}
        </main>
      </div>
    </>
  );
}
