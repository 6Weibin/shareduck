import { ApiError } from "./api";

export const ADMIN_TOKEN_KEY = "shareduck:admin-token";
export const ADMIN_EXPIRED_EVENT = "fileshare:admin-expired";

export interface AdminSessionInfo {
  token: string;
  expiresAt: string;
  idleExpiresAt: string;
}

export interface AdminSettings {
  allowedExtensions: string[];
  defaultExtensions: string[];
  extensionCount: number;
  inactiveDays: number;
  defaultInactiveDays: number;
  maxFileSizeBytes: number;
  publicRetentionDays: number;
  privateRetentionDays: number;
  cleanupIntervalMs: number;
  cleanupBatchSize: number;
}

export interface AdminUser {
  id: number;
  ipAddress: string;
  displayName: string;
  remarkName: string | null;
  online: boolean;
  blacklisted: boolean;
  fileCount: number;
  firstSeenAt: string | null;
  lastSeenAt: string | null;
  lastHeartbeatAt: string | null;
}

export interface AdminBlacklistEntry {
  id: number;
  ipAddress: string;
  reason: string | null;
  createdAt: string;
}

export interface AdminFile {
  id: number;
  name: string;
  size: number;
  type: "images" | "documents" | "videos" | "archives" | "others";
  uploader: string;
  uploaderIpAddress: string;
  scope: "public" | "private";
  recipientName: string | null;
  recipientIpAddress: string | null;
  uploadedAt: string;
  expiresAt: string | null;
  downloads: number;
  downloadUrl: string;
  previewUrl: string | null;
}

export interface AdminFilePage {
  items: AdminFile[];
  total: number;
  page: number;
  size: number;
}

export interface AdminMonitor {
  sampledAt: string;
  resources?: Record<string, unknown>;
  system?: Record<string, unknown>;
  deployment?: Record<string, unknown>;
  files?: Record<string, unknown>;
  processes?: Array<Record<string, unknown>>;
}

export function getAdminToken(): string | null {
  if (typeof window === "undefined") return null;
  return window.sessionStorage.getItem(ADMIN_TOKEN_KEY);
}

export function setAdminToken(token: string): void {
  window.sessionStorage.setItem(ADMIN_TOKEN_KEY, token);
}

export function clearAdminToken(): void {
  window.sessionStorage.removeItem(ADMIN_TOKEN_KEY);
}

async function adminRequest<T>(path: string, init?: RequestInit): Promise<T> {
  const token = getAdminToken();
  const response = await fetch(path, {
    ...init,
    headers: {
      "Content-Type": "application/json",
      ...(token ? { "X-Admin-Token": token } : {}),
      ...(init?.headers ?? {}),
    },
  });
  if (!response.ok) {
    let message = `请求失败：${response.status}`;
    let code: string | undefined;
    try {
      const body = await response.json() as { message?: string; code?: string; error?: string };
      message = body.message ?? body.error ?? message;
      code = body.code;
    } catch {
      // 非 JSON 错误响应。
    }
    if (response.status === 401 && token && getAdminToken() === token) {
      // 只清理本次请求实际使用的 token，避免旧请求误清除刚登录的新会话。
      clearAdminToken();
      window.dispatchEvent(new CustomEvent(ADMIN_EXPIRED_EVENT));
    }
    throw new ApiError(message, response.status, code);
  }
  if (response.status === 204) {
    return undefined as T;
  }
  return response.json() as Promise<T>;
}

export async function adminLogin(password: string): Promise<AdminSessionInfo> {
  const response = await fetch("/api/admin/auth/login", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ password }),
  });
  if (!response.ok) {
    let message = "密码错误";
    let code: string | undefined;
    try {
      const body = await response.json() as { message?: string; code?: string };
      message = body.message ?? message;
      code = body.code;
    } catch {
      // 忽略非 JSON 错误。
    }
    throw new ApiError(message, response.status, code);
  }
  return response.json() as Promise<AdminSessionInfo>;
}

export function adminLogout(): Promise<void> {
  return adminRequest<void>("/api/admin/auth/logout", { method: "POST" });
}

export function adminSession(): Promise<Record<string, unknown>> {
  return adminRequest<Record<string, unknown>>("/api/admin/auth/session");
}

export function adminChangePassword(currentPassword: string, newPassword: string): Promise<void> {
  return adminRequest<void>("/api/admin/auth/password", {
    method: "PUT",
    body: JSON.stringify({ currentPassword, newPassword }),
  });
}

export function fetchAdminSettings(): Promise<AdminSettings> {
  return adminRequest<AdminSettings>("/api/admin/settings");
}

export function saveAdminFileTypes(extensions: string[]): Promise<AdminSettings> {
  return adminRequest<AdminSettings>("/api/admin/settings/file-types", {
    method: "PUT",
    body: JSON.stringify({ extensions }),
  });
}

export function saveAdminInactiveDays(days: number): Promise<AdminSettings> {
  return adminRequest<AdminSettings>("/api/admin/settings/inactive-days", {
    method: "PUT",
    body: JSON.stringify({ days }),
  });
}

export function fetchAdminUsers(): Promise<AdminUser[]> {
  return adminRequest<AdminUser[]>("/api/admin/users");
}

export function fetchAdminBlacklist(): Promise<AdminBlacklistEntry[]> {
  return adminRequest<AdminBlacklistEntry[]>("/api/admin/blacklist");
}

export function addAdminBlacklist(ipAddress: string, reason: string): Promise<AdminBlacklistEntry> {
  return adminRequest<AdminBlacklistEntry>("/api/admin/blacklist", {
    method: "POST",
    body: JSON.stringify({ ipAddress, reason }),
  });
}

export function removeAdminBlacklist(id: number): Promise<void> {
  return adminRequest<void>(`/api/admin/blacklist/${id}`, { method: "DELETE" });
}

export function fetchAdminFiles(params: {
  page?: number;
  size?: number;
  keyword?: string;
  category?: string;
  scope?: string;
  sort?: string;
  order?: string;
} = {}): Promise<AdminFilePage> {
  const query = new URLSearchParams();
  query.set("page", String(params.page ?? 1));
  query.set("size", String(params.size ?? 100));
  if (params.keyword) query.set("keyword", params.keyword);
  if (params.category && params.category !== "all") query.set("category", params.category);
  if (params.scope && params.scope !== "all") query.set("scope", params.scope);
  query.set("sort", params.sort ?? "uploadedAt");
  query.set("order", params.order ?? "desc");
  return adminRequest<AdminFilePage>(`/api/admin/files?${query.toString()}`);
}

export function deleteAdminFile(id: number): Promise<void> {
  return adminRequest<void>(`/api/admin/files/${id}`, { method: "DELETE" });
}

export function uploadAdminFile(
  file: File,
  onProgress: (progress: number) => void,
): Promise<AdminFile> {
  return new Promise((resolve, reject) => {
    const token = getAdminToken();
    const formData = new FormData();
    formData.append("file", file);
    const xhr = new XMLHttpRequest();
    xhr.open("POST", "/api/admin/files");
    if (token) xhr.setRequestHeader("X-Admin-Token", token);
    xhr.upload.onprogress = (event) => {
      if (event.lengthComputable) {
        onProgress(Math.min(99, Math.round((event.loaded / event.total) * 100)));
      }
    };
    xhr.onload = () => {
      if (xhr.status >= 200 && xhr.status < 300) {
        onProgress(100);
        resolve(JSON.parse(xhr.responseText) as AdminFile);
        return;
      }
      let message = `上传失败：${xhr.status}`;
      try {
        const body = JSON.parse(xhr.responseText) as { message?: string; code?: string };
        message = body.message ?? message;
        if (xhr.status === 401) {
          clearAdminToken();
          window.dispatchEvent(new CustomEvent(ADMIN_EXPIRED_EVENT));
        }
      } catch {
        // 忽略非 JSON 错误。
      }
      reject(new ApiError(message, xhr.status));
    };
    xhr.onerror = () => reject(new Error("上传失败，请检查网络或服务状态"));
    xhr.send(formData);
  });
}

export function fetchAdminMonitor(): Promise<AdminMonitor> {
  return adminRequest<AdminMonitor>("/api/admin/monitor");
}

/**
 * 管理端媒体资源需要自定义请求头，不能直接交给 img/iframe 的 src。
 */
export async function fetchAdminBlob(url: string): Promise<Blob> {
  const token = getAdminToken();
  const response = await fetch(url, {
    headers: token ? { "X-Admin-Token": token } : {},
  });
  if (!response.ok) {
    let message = `请求失败：${response.status}`;
    try {
      const body = await response.json() as { message?: string; code?: string };
      message = body.message ?? message;
    } catch {
      // 忽略非 JSON 错误。
    }
    if (response.status === 401 && token && getAdminToken() === token) {
      clearAdminToken();
      window.dispatchEvent(new CustomEvent(ADMIN_EXPIRED_EVENT));
    }
    throw new ApiError(message, response.status);
  }
  return response.blob();
}

export async function downloadAdminUrl(url: string, fileName: string): Promise<void> {
  const blob = await fetchAdminBlob(url);
  const objectUrl = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = objectUrl;
  link.download = fileName;
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(objectUrl);
}
