import { useState, useRef, useCallback, useEffect } from "react";
import { BLOCKED_EVENT } from "../lib/api";
import {
  Search, FileText, Image, Film, Archive, File,
  Download, Upload, Users, HardDrive,
  CheckCircle2, Clock, Layers, ChevronRight, X,
  Plus, Check, Play, ZoomIn, Pencil,
  MoreVertical, Send, Bell, AlertCircle, Eye,
  Trash2,
} from "lucide-react";

// ── Types ────────────────────────────────────────────────────────────────────

type Category = "all" | "images" | "documents" | "videos" | "archives" | "others";

interface SharedFile {
  id: string; name: string; size: number; type: Category;
  uploader: string; uploadedAt: Date; downloads: number;
  accent: string; bg: string;
  downloadUrl: string; uploaderIpAddress?: string;
  previewUrl?: string | null; // image src or video src
}
interface OnlineUser {
  id: string; ipAddress: string; name: string; remarkName?: string | null; initials: string;
  joinedAt: Date; lastSeenAt: Date; lastHeartbeatAt?: Date | null;
  filesShared: number; status: "active" | "offline"; hue: number; current: boolean;
  unreadPrivateCount?: number;
}
interface UploadTask {
  id: string; name: string; size: number; progress: number; status: "uploading" | "done" | "error";
  error?: string;
}
interface PrivateUploadTask {
  id: string; name: string; progress: number; status: "uploading" | "error";
  error?: string;
}
type PrivateMessageKind = "file" | "text";

interface PrivateConversation {
  peerUserId: string; peerDisplayName: string; peerIpAddress: string;
  lastSharedAt: Date | null; lastFileName: string | null;
  lastMessageType: PrivateMessageKind | null; lastMessagePreview: string | null;
  unreadCount: number;
}
interface PrivateMessageBase {
  key: string; id: string;
  senderUserId: string; senderDisplayName: string; receiverUserId: string; receiverDisplayName: string;
  sentAt: Date; mine: boolean; read: boolean;
}
interface PrivateFileMessage extends PrivateMessageBase {
  kind: "file"; fileId: string; name: string; size: number; type: Category;
  downloads: number; downloadUrl: string; previewUrl?: string | null;
  accent: string; bg: string;
}
interface PrivateTextMessage extends PrivateMessageBase {
  kind: "text"; content: string;
}
type PrivateShareMessage = PrivateFileMessage | PrivateTextMessage;
interface PrivateToast {
  id: string; peerUserId: string; peerDisplayName: string; count: number; preview: string | null;
}
interface ApiUser {
  id: number;
  ipAddress: string;
  remarkName: string | null;
  displayName: string;
  current: boolean;
  firstSeenAt: string;
  lastSeenAt: string;
  lastHeartbeatAt: string | null;
  status: "active" | "offline";
}
interface ApiSharedFile {
  id: number;
  name: string;
  size: number;
  type: Category;
  uploader: string;
  uploaderIpAddress: string;
  uploadedAt: string;
  downloads: number;
  downloadUrl: string;
  previewUrl: string | null;
}
interface ApiPrivateConversation {
  peerUserId: number;
  peerDisplayName: string;
  peerIpAddress: string;
  lastSharedAt: string | null;
  lastFileName: string | null;
  lastMessageType: PrivateMessageKind | null;
  lastMessagePreview: string | null;
  unreadCount: number;
}
interface ApiPrivateConversationMessage {
  id: number;
  kind: PrivateMessageKind;
  senderUserId: number;
  senderDisplayName: string;
  receiverUserId: number;
  receiverDisplayName: string;
  sentAt: string;
  mine: boolean;
  read: boolean;
  content: string | null;
  fileId: number | null;
  name: string | null;
  size: number | null;
  type: Category | null;
  downloads: number | null;
  downloadUrl: string | null;
  previewUrl: string | null;
}
interface ApiPrivateReadResult {
  peerUserId: number;
  unreadCount: number;
}
type ChatSocketEventType = "connected" | "message" | "sent" | "read" | "error" | "pong";
interface ChatSocketEnvelope {
  type: ChatSocketEventType;
  message?: ApiPrivateConversationMessage;
  clientMessageId?: string;
  readerUserId?: number;
  peerUserId?: number;
  unreadCount?: number;
  error?: string;
}
interface ChatSendResult {
  ok: boolean;
  error?: string;
  transportError?: boolean;
}

// ── Helpers ──────────────────────────────────────────────────────────────────

function formatBytes(b: number) {
  if (b < 1024) return `${b} B`;
  if (b < 1048576) return `${(b / 1024).toFixed(1)} KB`;
  if (b < 1073741824) return `${(b / 1048576).toFixed(1)} MB`;
  return `${(b / 1073741824).toFixed(2)} GB`;
}
function formatRel(d: Date) {
  const s = Math.floor((Date.now() - d.getTime()) / 1000);
  if (s < 60) return `${s}秒前`;
  if (s < 3600) return `${Math.floor(s / 60)}分钟前`;
  if (s < 86400) return `${Math.floor(s / 3600)}小时前`;
  return `${Math.floor(s / 86400)}天前`;
}
function guessCategory(n: string): Category {
  const e = n.split(".").pop()?.toLowerCase() ?? "";
  if (["png","jpg","jpeg","gif","webp","svg"].includes(e)) return "images";
  if (["pdf","doc","docx","txt","md","xls","xlsx","ppt","pptx"].includes(e)) return "documents";
  if (["mp4","mov","avi","mkv","webm"].includes(e)) return "videos";
  if (["zip","tar","gz","rar","7z","bz2"].includes(e)) return "archives";
  return "others";
}

const PREVIEWABLE_DOCUMENT_EXTENSIONS = new Set([
  "pdf", "md", "markdown", "txt", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
]);
const HTML_PREVIEW_EXTENSIONS = new Set([
  "md", "markdown", "txt", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
]);

function getFileExtension(name: string): string {
  return name.split(".").pop()?.toLowerCase() ?? "";
}

function canPreviewFile(file: SharedFile): boolean {
  if (!file.previewUrl) return false;
  if (file.type === "images" || file.type === "videos") return true;
  return PREVIEWABLE_DOCUMENT_EXTENSIONS.has(getFileExtension(file.name));
}

const HEARTBEAT_INTERVAL_MS = 30_000;
const LIST_REFRESH_INTERVAL_MS = 5_000;
const REMARK_MAX_LENGTH = 30;
const CHAT_SOCKET_PATH = "/ws/private-chat";
const CHAT_RECONNECT_MIN_MS = 1_000;
const CHAT_RECONNECT_MAX_MS = 5_000;
const CHAT_PING_INTERVAL_MS = 25_000;
const CHAT_SEND_TIMEOUT_MS = 10_000;

/**
 * IP 用户接口调用工具。
 *
 * by AI.Coding
 */
async function requestJson<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch(path, {
    ...init,
    headers: {
      "Content-Type": "application/json",
      ...(init?.headers ?? {}),
    },
  });
  if (!response.ok) {
    let message = `请求失败：${response.status}`;
    let code: string | undefined;
    try {
      const body = await response.json() as { message?: string; error?: string; code?: string };
      // 优先展示后端返回的错误信息，便于备注名校验失败时给出明确反馈。
      message = body.message ?? body.error ?? message;
      code = body.code;
    } catch {
      // 非 JSON 错误响应保持通用提示，避免错误处理本身影响页面可用性。
    }
    if (response.status === 403 && code === "IP_BLACKLISTED") {
      window.dispatchEvent(new CustomEvent(BLOCKED_EVENT));
    }
    throw new Error(message);
  }
  return response.json() as Promise<T>;
}

/**
 * 获取当前 IP 用户。
 *
 * by AI.Coding
 */
function fetchCurrentUser(): Promise<ApiUser> {
  return requestJson<ApiUser>("/api/users/current");
}

/**
 * 查询用户列表，包含在线和离线用户。
 *
 * by AI.Coding
 */
function fetchOnlineUsers(): Promise<ApiUser[]> {
  return requestJson<ApiUser[]>("/api/users/online");
}

/**
 * 发送当前 IP 用户心跳。
 *
 * by AI.Coding
 */
function sendHeartbeat(): Promise<ApiUser> {
  return requestJson<ApiUser>("/api/users/current/heartbeat", { method: "POST" });
}

/**
 * 修改当前 IP 用户备注名。
 *
 * by AI.Coding
 */
function updateCurrentUserRemark(remarkName: string): Promise<ApiUser> {
  return requestJson<ApiUser>("/api/users/current/remark", {
    method: "PUT",
    body: JSON.stringify({ remarkName }),
  });
}

/**
 * 查询共享文件列表。
 *
 * by AI.Coding
 */
function fetchFiles(): Promise<ApiSharedFile[]> {
  return requestJson<ApiSharedFile[]>("/api/files");
}

/**
 * 删除当前用户上传的文件。
 *
 * by AI.Coding
 */
async function deleteSharedFile(fileId: string): Promise<void> {
  const response = await fetch(`/api/files/${fileId}`, { method: "DELETE" });
  if (response.ok) return;
  let message = `删除失败：${response.status}`;
  try {
    const body = await response.json() as { message?: string; error?: string };
    message = body.message ?? body.error ?? message;
  } catch {
    // 删除接口异常响应不一定是 JSON，保留状态码便于定位问题。
  }
  throw new Error(message);
}

/**
 * 上传单个共享文件并回传真实进度。
 *
 * by AI.Coding
 */
function uploadFile(file: globalThis.File, onProgress: (progress: number) => void): Promise<ApiSharedFile> {
  return new Promise((resolve, reject) => {
    const formData = new FormData();
    formData.append("file", file);
    const xhr = new XMLHttpRequest();
    xhr.open("POST", "/api/files");
    xhr.upload.onprogress = (event) => {
      if (event.lengthComputable) {
        onProgress(Math.min(99, Math.round((event.loaded / event.total) * 100)));
      }
    };
    xhr.onload = () => {
      if (xhr.status >= 200 && xhr.status < 300) {
        onProgress(100);
        resolve(JSON.parse(xhr.responseText) as ApiSharedFile);
        return;
      }
      reject(new Error(resolveUploadError(xhr)));
    };
    xhr.onerror = () => reject(new Error("上传失败，请检查网络或服务状态"));
    xhr.send(formData);
  });
}

/**
 * 解析上传失败信息。
 *
 * by AI.Coding
 */
function resolveUploadError(xhr: XMLHttpRequest) {
  try {
    const body = JSON.parse(xhr.responseText) as { message?: string; error?: string };
    return body.message ?? body.error ?? `上传失败：${xhr.status}`;
  } catch {
    return `上传失败：${xhr.status}`;
  }
}

/**
 * 触发浏览器下载二进制内容。
 *
 * by AI.Coding
 */
function triggerBlobDownload(blob: Blob, fileName: string) {
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = fileName;
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}

/**
 * 触发浏览器下载链接。
 *
 * by AI.Coding
 */
function triggerUrlDownload(url: string) {
  const link = document.createElement("a");
  link.href = url;
  document.body.appendChild(link);
  link.click();
  link.remove();
}

/**
 * 下载后端生成的批量 zip。
 *
 * by AI.Coding
 */
async function downloadBatchFiles(files: SharedFile[]) {
  const response = await fetch("/api/files/batch-download", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ fileIds: files.map(file => Number(file.id)) }),
  });
  if (!response.ok) {
    throw new Error(`批量下载失败：${response.status}`);
  }
  const blob = await response.blob();
  triggerBlobDownload(blob, `fileshare-${new Date().toISOString().replace(/[:.]/g, "-")}.zip`);
}

/**
 * 查询点对点共享会话摘要。
 *
 * by AI.Coding
 */
function fetchPrivateConversations(): Promise<ApiPrivateConversation[]> {
  return requestJson<ApiPrivateConversation[]>("/api/private-shares/conversations");
}

/**
 * 查询指定用户会话内的完整消息时间线（文件与文本）。
 *
 * by AI.Coding
 */
function fetchPrivateConversationMessages(peerUserId: string): Promise<ApiPrivateConversationMessage[]> {
  return requestJson<ApiPrivateConversationMessage[]>(`/api/private-shares/conversations/${peerUserId}/messages`);
}

/**
 * 向指定用户发送文本消息。
 *
 * by AI.Coding
 */
function sendPrivateTextMessage(peerUserId: string, content: string): Promise<ApiPrivateConversationMessage> {
  return requestJson<ApiPrivateConversationMessage>(`/api/private-shares/conversations/${peerUserId}/messages`, {
    method: "POST",
    body: JSON.stringify({ content }),
  });
}

/**
 * 在聊天会话内上传文件并回传上传进度。
 *
 * by AI.Coding
 */
function uploadPrivateShareFile(
  peerUserId: string,
  file: globalThis.File,
  onProgress: (progress: number) => void,
): Promise<ApiPrivateConversationMessage> {
  return new Promise((resolve, reject) => {
    const formData = new FormData();
    formData.append("file", file);
    const xhr = new XMLHttpRequest();
    xhr.open("POST", `/api/private-shares/conversations/${peerUserId}/files`);
    xhr.upload.onprogress = (event) => {
      if (event.lengthComputable) {
        onProgress(Math.min(99, Math.round((event.loaded / event.total) * 100)));
      }
    };
    xhr.onload = () => {
      if (xhr.status >= 200 && xhr.status < 300) {
        onProgress(100);
        resolve(JSON.parse(xhr.responseText) as ApiPrivateConversationMessage);
        return;
      }
      reject(new Error(resolveUploadError(xhr)));
    };
    xhr.onerror = () => reject(new Error("文件上传失败，请检查网络或服务状态"));
    xhr.send(formData);
  });
}

/**
 * 标记聊天会话为已读。
 *
 * by AI.Coding
 */
function markPrivateConversationRead(peerUserId: string): Promise<ApiPrivateReadResult> {
  return requestJson<ApiPrivateReadResult>(`/api/private-shares/conversations/${peerUserId}/read`, { method: "POST" });
}

/**
 * 将接口时间转换为前端 Date。
 *
 * by AI.Coding
 */
function parseApiDate(value: string | null | undefined): Date | null {
  if (!value) return null;
  return new Date(value);
}

/**
 * 根据展示名生成头像缩写。
 *
 * by AI.Coding
 */
function buildInitials(displayName: string) {
  const chars = Array.from(displayName.replace(/[.\-_:：\s]/g, "")).slice(0, 2);
  return chars.length > 0 ? chars.join("").toUpperCase() : "IP";
}

/**
 * 根据 IP 生成稳定头像色相。
 *
 * by AI.Coding
 */
function hashHue(seed: string) {
  let hash = 0;
  Array.from(seed).forEach((char) => {
    hash = (hash * 31 + char.charCodeAt(0)) % 360;
  });
  return hash;
}

/**
 * 转换后端用户对象为页面展示模型。
 *
 * by AI.Coding
 */
function toOnlineUser(apiUser: ApiUser): OnlineUser {
  const firstSeenAt = parseApiDate(apiUser.firstSeenAt) ?? new Date();
  const lastSeenAt = parseApiDate(apiUser.lastSeenAt) ?? firstSeenAt;
  return {
    id: String(apiUser.id),
    ipAddress: apiUser.ipAddress,
    name: apiUser.displayName,
    remarkName: apiUser.remarkName,
    initials: buildInitials(apiUser.displayName),
    joinedAt: firstSeenAt,
    lastSeenAt,
    lastHeartbeatAt: parseApiDate(apiUser.lastHeartbeatAt),
    filesShared: 0,
    status: apiUser.status,
    hue: hashHue(apiUser.ipAddress),
    current: apiUser.current,
  };
}

/**
 * 转换后端文件对象为页面展示模型。
 *
 * by AI.Coding
 */
function toSharedFile(apiFile: ApiSharedFile): SharedFile {
  const type = apiFile.type;
  const colors = TYPE_ACCENT[type] ?? TYPE_ACCENT.others;
  return {
    id: String(apiFile.id),
    name: apiFile.name,
    size: apiFile.size,
    type,
    uploader: apiFile.uploader,
    uploaderIpAddress: apiFile.uploaderIpAddress,
    uploadedAt: parseApiDate(apiFile.uploadedAt) ?? new Date(),
    downloads: apiFile.downloads,
    accent: colors.accent,
    bg: colors.bg,
    downloadUrl: apiFile.downloadUrl,
    previewUrl: apiFile.previewUrl,
  };
}

/**
 * 转换点对点共享会话摘要为前端状态。
 *
 * by AI.Coding
 */
function toPrivateConversation(apiConversation: ApiPrivateConversation): PrivateConversation {
  return {
    peerUserId: String(apiConversation.peerUserId),
    peerDisplayName: apiConversation.peerDisplayName,
    peerIpAddress: apiConversation.peerIpAddress,
    lastSharedAt: parseApiDate(apiConversation.lastSharedAt),
    lastFileName: apiConversation.lastFileName,
    lastMessageType: apiConversation.lastMessageType,
    lastMessagePreview: apiConversation.lastMessagePreview,
    unreadCount: apiConversation.unreadCount,
  };
}

/**
 * 转换点对点会话消息为前端消息状态，按 kind 区分文件与文本。
 *
 * by AI.Coding
 */
function toPrivateShareMessage(apiMessage: ApiPrivateConversationMessage): PrivateShareMessage {
  const base = {
    key: `${apiMessage.kind}-${apiMessage.id}`,
    id: String(apiMessage.id),
    senderUserId: String(apiMessage.senderUserId),
    senderDisplayName: apiMessage.senderDisplayName,
    receiverUserId: String(apiMessage.receiverUserId),
    receiverDisplayName: apiMessage.receiverDisplayName,
    sentAt: parseApiDate(apiMessage.sentAt) ?? new Date(),
    mine: apiMessage.mine,
    read: apiMessage.read,
  };
  if (apiMessage.kind === "text") {
    const textMessage: PrivateTextMessage = {
      ...base,
      kind: "text",
      content: apiMessage.content ?? "",
    };
    return textMessage;
  }
  const name = apiMessage.name ?? "";
  const type = apiMessage.type ?? guessCategory(name);
  const colors = TYPE_ACCENT[type] ?? TYPE_ACCENT.others;
  const fileMessage: PrivateFileMessage = {
    ...base,
    kind: "file",
    fileId: String(apiMessage.fileId ?? ""),
    name,
    size: apiMessage.size ?? 0,
    type,
    downloads: apiMessage.downloads ?? 0,
    downloadUrl: apiMessage.downloadUrl ?? "",
    previewUrl: apiMessage.previewUrl,
    accent: colors.accent,
    bg: colors.bg,
  };
  return fileMessage;
}

const TYPE_ACCENT: Record<Category, { accent: string; bg: string }> = {
  all:       { accent: "#5b6af0", bg: "#eef0fd" },
  images:    { accent: "#a855f7", bg: "#f5eeff" },
  documents: { accent: "#5b6af0", bg: "#eef0fd" },
  videos:    { accent: "#ec4899", bg: "#fef0f7" },
  archives:  { accent: "#f59e0b", bg: "#fff8ed" },
  others:    { accent: "#10b981", bg: "#edfaf5" },
};
const CATEGORY_META: Record<Category, { label: string; icon: React.ReactNode }> = {
  all:       { label: "全部",   icon: <HardDrive size={13} /> },
  images:    { label: "图片",   icon: <Image size={13} /> },
  documents: { label: "文档",   icon: <FileText size={13} /> },
  videos:    { label: "视频",   icon: <Film size={13} /> },
  archives:  { label: "压缩包", icon: <Archive size={13} /> },
  others:    { label: "其他",   icon: <File size={13} /> },
};
const ROTATIONS = [-5, 3, -2, 6, -4, 2, -6, 4];
const OFFSETS   = [0, 3, -2, 1, -1, 4, -3, 2];

function useIsMobile() {
  const [mobile, setMobile] = useState(() => typeof window !== "undefined" && window.innerWidth < 768);
  useEffect(() => {
    const fn = () => setMobile(window.innerWidth < 768);
    window.addEventListener("resize", fn);
    return () => window.removeEventListener("resize", fn);
  }, []);
  return mobile;
}

function FileIcon({ type, accent, bg, size = 20 }: { type: Category; accent: string; bg: string; size?: number }) {
  const map: Record<Category, React.ReactNode> = {
    images: <Image size={size}/>, documents: <FileText size={size}/>,
    videos: <Film size={size}/>,  archives: <Archive size={size}/>,
    others: <File size={size}/>,  all: <File size={size}/>,
  };
  return (
    <div className="rounded-xl flex items-center justify-center flex-shrink-0"
      style={{ backgroundColor: bg, color: accent, width: size + 20, height: size + 20 }}>
      {map[type]}
    </div>
  );
}

// ── Preview Modal ─────────────────────────────────────────────────────────────

function PreviewModal({ file, onClose, onDownload }: { file: SharedFile; onClose: () => void; onDownload: (file: SharedFile) => void }) {
  const extension = getFileExtension(file.name);
  const isImage = file.type === "images" && !!file.previewUrl;
  const isVideo = file.type === "videos" && !!file.previewUrl;
  const isPdf = extension === "pdf" && !!file.previewUrl;
  const isHtmlDocument = HTML_PREVIEW_EXTENSIONS.has(extension) && !!file.previewUrl;
  const canRender = isImage || isVideo || isPdf || isHtmlDocument;
  const isWide = isPdf || isHtmlDocument;

  // Close on Escape
  useEffect(() => {
    const fn = (e: KeyboardEvent) => { if (e.key === "Escape") onClose(); };
    window.addEventListener("keydown", fn);
    return () => window.removeEventListener("keydown", fn);
  }, [onClose]);

  return (
    <div
      className="fixed inset-0 z-[90] flex items-center justify-center p-4"
      style={{ backgroundColor: "rgba(10,12,20,0.85)", backdropFilter: "blur(8px)" }}
      onClick={onClose}
    >
      <div
        className={`relative w-full ${isWide ? "max-w-5xl" : "max-w-4xl"} max-h-[90vh] flex flex-col rounded-3xl overflow-hidden shadow-[0_32px_80px_rgba(0,0,0,0.5)]`}
        onClick={e => e.stopPropagation()}
        style={{ animation: "previewIn 0.22s cubic-bezier(.34,1.56,.64,1)" }}
      >
        {/* Top bar */}
        <div className="flex items-center gap-3 px-5 py-3.5 bg-[#1a1d2e]/95 backdrop-blur-sm flex-shrink-0">
          <div className="w-8 h-8 rounded-xl flex items-center justify-center flex-shrink-0"
            style={{ backgroundColor: file.bg, color: file.accent }}>
            {isImage ? <Image size={16}/> : isVideo ? <Film size={16}/> : <FileText size={16}/>}
          </div>
          <div className="flex-1 min-w-0">
            <div className="text-sm font-semibold text-white truncate">{file.name}</div>
            <div className="text-[11px] text-[#8890aa] mt-0.5">{file.uploader} · {formatBytes(file.size)} · {formatRel(file.uploadedAt)}</div>
          </div>
          <button
            onClick={() => onDownload(file)}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-[#5b6af0] text-white text-xs font-semibold hover:bg-[#4a58e0] transition-colors flex-shrink-0"
          >
            <Download size={13}/>下载
          </button>
          <button
            onClick={onClose}
            className="w-8 h-8 flex items-center justify-center rounded-xl bg-white/10 hover:bg-white/20 text-white transition-colors flex-shrink-0"
          >
            <X size={16}/>
          </button>
        </div>

        {/* Content */}
        <div className={isWide
          ? "flex-1 min-h-0 bg-white overflow-hidden"
          : "flex-1 bg-[#0d1017] flex items-center justify-center overflow-hidden min-h-0"}>
          {isImage && (
            <img
              src={file.previewUrl}
              alt={file.name}
              className="max-w-full max-h-[75vh] object-contain"
              style={{ display: "block" }}
            />
          )}
          {isVideo && (
            <video
              src={file.previewUrl}
              controls
              autoPlay
              className="max-w-full max-h-[75vh]"
              style={{ display: "block", outline: "none" }}
            />
          )}
          {isPdf && (
            <iframe
              src={file.previewUrl as string}
              title={file.name}
              className="border-0 w-full h-[78vh]"
            />
          )}
          {isHtmlDocument && (
            <iframe
              src={file.previewUrl as string}
              title={file.name}
              sandbox=""
              className="border-0 w-full h-[78vh] bg-white"
            />
          )}
          {!canRender && (
            <div className="flex flex-col items-center gap-3 text-[#8890aa] py-20">
              <FileText size={48} className="opacity-20"/>
              <p className="text-sm">{file.previewUrl ? "该格式暂不支持在线预览" : "预览不可用"}</p>
              <button
                onClick={() => onDownload(file)}
                className="flex items-center gap-1.5 px-4 py-2 rounded-xl bg-[#5b6af0] text-white text-xs font-semibold hover:bg-[#4a58e0]"
              >
                <Download size={13}/>下载查看
              </button>
            </div>
          )}
        </div>
      </div>

      <style>{`
        @keyframes previewIn {
          from { opacity: 0; transform: scale(0.94) translateY(12px); }
          to   { opacity: 1; transform: scale(1) translateY(0); }
        }
      `}</style>
    </div>
  );
}

// ── Desktop FileCard ──────────────────────────────────────────────────────────

/**
 * 桌面端文件卡片。
 *
 * by AI.Coding
 */
function DesktopFileCard({ file, canDelete, onDragStart, onDragEnd, onPreview, onDownload, onDelete }: {
  file: SharedFile;
  canDelete: boolean;
  onDragStart: (f: SharedFile) => void;
  onDragEnd: () => void;
  onPreview: (f: SharedFile) => void;
  onDownload: (f: SharedFile) => void;
  onDelete: (f: SharedFile) => void;
}) {
  const ext = file.name.split(".").pop()?.toUpperCase() ?? "FILE";
  const base = file.name.replace(/\.[^.]+$/, "");
  const [dragging, setDragging] = useState(false);
  const canPreview = canPreviewFile(file);
  const showThumbnail = canPreview && (file.type === "images" || file.type === "videos");

  return (
    <div
      draggable
      onDragStart={(e) => { e.dataTransfer.effectAllowed = "copy"; e.dataTransfer.setData("fileId", file.id); setDragging(true); onDragStart(file); }}
      onDragEnd={() => { setDragging(false); onDragEnd(); }}
      className={`group bg-white rounded-2xl flex flex-col border transition-all duration-200 select-none overflow-hidden
        ${dragging ? "opacity-40 scale-95 border-[#5b6af0] shadow-none cursor-grabbing"
          : "border-transparent shadow-[0_2px_12px_rgba(0,0,0,0.06)] hover:shadow-[0_6px_24px_rgba(0,0,0,0.12)] hover:border-[rgba(91,106,240,0.15)] cursor-grab"}`}
    >
      {/* Image/Video thumbnail area */}
      {showThumbnail && (
        <div
          className="relative w-full h-32 flex-shrink-0 overflow-hidden bg-[#f0f2f7] cursor-pointer"
          onClick={() => onPreview(file)}
        >
          {file.type === "images" && (
            <img src={file.previewUrl} alt={file.name} className="w-full h-full object-cover transition-transform duration-300 group-hover:scale-105"/>
          )}
          {file.type === "videos" && (
            <div className="w-full h-full flex items-center justify-center" style={{ background: `linear-gradient(135deg, ${file.bg} 0%, ${file.accent}22 100%)` }}>
              <Film size={32} style={{ color: file.accent, opacity: 0.4 }}/>
            </div>
          )}
          {/* Hover overlay */}
          <div className="absolute inset-0 bg-black/0 group-hover:bg-black/30 transition-colors duration-200 flex items-center justify-center">
            <div className="opacity-0 group-hover:opacity-100 transition-opacity duration-200 w-10 h-10 rounded-full bg-white/90 flex items-center justify-center shadow-lg">
              {file.type === "images" ? <ZoomIn size={18} className="text-[#1a1d2e]"/> : <Play size={18} className="text-[#1a1d2e] translate-x-0.5"/>}
            </div>
          </div>
          {/* Type badge on thumbnail */}
          <div className="absolute top-2 right-2 text-[10px] font-semibold px-2 py-0.5 rounded-md tracking-wide shadow-sm"
            style={{ backgroundColor: file.bg, color: file.accent }}>{ext}</div>
        </div>
      )}

      <div className="p-4 flex flex-col gap-3 flex-1">
        {/* Icon + ext badge when no thumbnail */}
        {!showThumbnail && (
          <div className="flex items-start justify-between">
            <FileIcon type={file.type} accent={file.accent} bg={file.bg}/>
            <span className="text-[10px] font-semibold px-2 py-0.5 rounded-md tracking-wide"
              style={{ backgroundColor: file.bg, color: file.accent }}>{ext}</span>
          </div>
        )}

        <div>
          <div className="text-sm font-semibold text-[#1a1d2e] leading-snug line-clamp-2 break-all">{base}</div>
          <div className="text-xs text-[#8890aa] mt-1">{file.uploader}</div>
        </div>

        <div className="mt-auto flex items-center justify-between pt-2 border-t border-[#f0f2f7]">
          <div className="flex items-center gap-3">
            <span className="text-[11px] font-mono text-[#8890aa]">{formatBytes(file.size)}</span>
            <span className="flex items-center gap-1 text-[11px] text-[#8890aa]"><Download size={10}/>{file.downloads}</span>
          </div>
          <div className="flex items-center gap-1.5">
            <span className="text-[10px] text-[#b0b8cc]">{formatRel(file.uploadedAt)}</span>
            {canPreview && !showThumbnail && (
              <button
                title="在线预览"
                onClick={(e) => { e.stopPropagation(); onPreview(file); }}
                className="opacity-0 group-hover:opacity-100 transition-opacity flex items-center gap-1 px-2.5 py-1 rounded-lg text-[11px] font-semibold bg-[#eef0fd] text-[#5b6af0]"
              >
                <Eye size={10}/>预览
              </button>
            )}
            <button onClick={(e) => { e.stopPropagation(); onDownload(file); }}
              className="opacity-0 group-hover:opacity-100 transition-opacity flex items-center gap-1 px-2.5 py-1 rounded-lg text-[11px] font-semibold text-white"
              style={{ backgroundColor: file.accent }}>
              <Download size={10}/>下载
            </button>
            {canDelete && (
              <button
                title="删除文件"
                onClick={(e) => { e.stopPropagation(); onDelete(file); }}
                className="opacity-0 group-hover:opacity-100 transition-opacity flex h-6 w-6 items-center justify-center rounded-lg bg-rose-50 text-rose-500 hover:bg-rose-100"
              >
                <Trash2 size={11}/>
              </button>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}

// ── Mobile FileRow ────────────────────────────────────────────────────────────

/**
 * 移动端文件行。
 *
 * by AI.Coding
 */
function MobileFileRow({ file, inBatch, canDelete, onToggleBatch, onPreview, onDownload, onDelete }: {
  file: SharedFile; inBatch: boolean; canDelete: boolean;
  onToggleBatch: (f: SharedFile) => void;
  onPreview: (f: SharedFile) => void;
  onDownload: (f: SharedFile) => void;
  onDelete: (f: SharedFile) => void;
}) {
  const ext = file.name.split(".").pop()?.toUpperCase() ?? "FILE";
  const base = file.name.replace(/\.[^.]+$/, "");
  const canPreview = canPreviewFile(file);

  return (
    <div className="flex items-center gap-3 px-4 py-3 bg-white border-b border-[#f4f5f8] transition-colors">
      {/* Thumbnail or icon */}
      <div
        className={`w-12 h-12 rounded-xl flex-shrink-0 overflow-hidden flex items-center justify-center relative ${canPreview ? "cursor-pointer" : ""}`}
        style={{ backgroundColor: file.bg }}
        onClick={() => canPreview && onPreview(file)}
      >
        {file.type === "images" && file.previewUrl ? (
          <img src={file.previewUrl} alt={file.name} className="w-full h-full object-cover"/>
        ) : (
          <span style={{ color: file.accent }}>
            {file.type === "images" ? <Image size={20}/> : file.type === "videos" ? <Film size={20}/> :
             file.type === "documents" ? <FileText size={20}/> : file.type === "archives" ? <Archive size={20}/> : <File size={20}/>}
          </span>
        )}
        {file.type === "videos" && canPreview && (
          <div className="absolute inset-0 flex items-center justify-center bg-black/20">
            <Play size={14} className="text-white translate-x-0.5"/>
          </div>
        )}
      </div>

      <div className="flex-1 min-w-0">
        <div className="text-sm font-semibold text-[#1a1d2e] truncate">
          {base}<span className="text-[#b0b8cc] font-normal">.{ext.toLowerCase()}</span>
        </div>
        <div className="flex items-center gap-2 mt-0.5">
          <span className="text-[11px] text-[#8890aa]">{file.uploader}</span>
          <span className="text-[10px] font-mono text-[#b0b8cc]">{formatBytes(file.size)}</span>
        </div>
      </div>

      <div className="flex items-center gap-2 flex-shrink-0">
        <button onClick={() => onToggleBatch(file)}
          className={`w-7 h-7 rounded-full flex items-center justify-center border-2 transition-all ${inBatch ? "border-[#5b6af0] bg-[#5b6af0]" : "border-[#dde1ee] bg-white"}`}>
          {inBatch ? <Check size={13} className="text-white"/> : <Plus size={13} className="text-[#8890aa]"/>}
        </button>
        {canPreview && file.type !== "images" && file.type !== "videos" && (
          <button onClick={() => onPreview(file)} title="在线预览"
            className="w-7 h-7 rounded-full flex items-center justify-center bg-[#eef0fd] hover:bg-[#dfe3ff] transition-colors">
            <Eye size={13} className="text-[#5b6af0]"/>
          </button>
        )}
        <button onClick={() => onDownload(file)}
          className="w-7 h-7 rounded-full flex items-center justify-center bg-[#f0f2f7] hover:bg-[#eef0fd] transition-colors">
          <Download size={13} className="text-[#5b6af0]"/>
        </button>
        {canDelete && (
          <button onClick={() => onDelete(file)}
            className="w-7 h-7 rounded-full flex items-center justify-center bg-rose-50 hover:bg-rose-100 transition-colors">
            <Trash2 size={13} className="text-rose-500"/>
          </button>
        )}
      </div>
    </div>
  );
}

// ── Floating batch zone (desktop) ─────────────────────────────────────────────

function FloatingBatchZone({ batchFiles, isFileDragging, draggedFileRef, onAdd, onDownloadAll, onClear }: {
  batchFiles: SharedFile[]; isFileDragging: boolean;
  draggedFileRef: React.MutableRefObject<SharedFile | null>;
  onAdd: (f: SharedFile) => void; onDownloadAll: () => void; onClear: () => void;
}) {
  const [over, setOver] = useState(false);
  const counter = useRef(0);
  const visible = batchFiles.slice(-5);
  const total = formatBytes(batchFiles.reduce((s, f) => s + f.size, 0));

  if (!isFileDragging && batchFiles.length === 0) return null;

  return (
    <div className="absolute bottom-6 right-6 z-30 w-56"
      onDragEnter={(e) => { e.preventDefault(); counter.current++; setOver(true); }}
      onDragOver={(e) => e.preventDefault()}
      onDragLeave={() => { counter.current--; if (counter.current === 0) setOver(false); }}
      onDrop={(e) => { e.preventDefault(); counter.current = 0; setOver(false); const f = draggedFileRef.current; if (f) onAdd(f); }}>
      <div className={`rounded-3xl p-4 flex flex-col gap-3 transition-all duration-200 shadow-[0_8px_40px_rgba(91,106,240,0.2)]
        ${over ? "bg-[#eef0fd] ring-2 ring-[#5b6af0]" : "bg-white/90 backdrop-blur-sm border border-[rgba(91,106,240,0.15)]"}`}>
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-1.5">
            <Layers size={13} className="text-[#5b6af0]"/>
            <span className="text-[11px] font-bold text-[#5b6af0] uppercase tracking-wide">批量下载</span>
          </div>
          {batchFiles.length > 0 && <button onClick={onClear} className="text-[#8890aa] hover:text-[#1a1d2e] p-0.5"><X size={13}/></button>}
        </div>
        {batchFiles.length === 0 ? (
          <div className={`h-24 flex flex-col items-center justify-center gap-2 rounded-2xl border-2 border-dashed transition-colors ${over ? "border-[#5b6af0] bg-[#eef0fd]" : "border-[#dde1ee]"}`}>
            <Layers size={20} className={over ? "text-[#5b6af0]" : "text-[#c8cdd8]"}/>
            <span className={`text-[10px] font-medium ${over ? "text-[#5b6af0]" : "text-[#b0b8cc]"}`}>{over ? "松开以加入队列" : "拖入文件"}</span>
          </div>
        ) : (
          <>
            <div className="relative h-20 flex items-center justify-center">
              {visible.map((f, i) => (
                <div key={f.id} className="absolute w-16 h-14 rounded-xl flex items-center justify-center border-2 border-white shadow-md overflow-hidden"
                  style={{ backgroundColor: f.bg, color: f.accent, transform: `rotate(${ROTATIONS[i]}deg) translateX(${OFFSETS[i]}px)`, zIndex: i + 1, transition: "all 0.35s cubic-bezier(.34,1.56,.64,1)" }}>
                  {f.type === "images" && f.previewUrl
                    ? <img src={f.previewUrl} alt="" className="w-full h-full object-cover"/>
                    : f.type === "images" ? <Image size={16}/> : f.type === "documents" ? <FileText size={16}/> : f.type === "videos" ? <Film size={16}/> : f.type === "archives" ? <Archive size={16}/> : <File size={16}/>}
                </div>
              ))}
              <div className="absolute -top-1 -right-1 min-w-5 h-5 px-1.5 rounded-full bg-[#5b6af0] text-white text-[10px] font-bold flex items-center justify-center shadow-sm z-10">
                {batchFiles.length}
              </div>
              {over && <div className="absolute inset-0 rounded-xl flex items-center justify-center bg-[#eef0fd]/80 z-20 text-[11px] font-semibold text-[#5b6af0]">松开以加入</div>}
            </div>
            <div className="flex items-center gap-2">
              <div className="flex-1 min-w-0">
                <div className="text-[10px] font-semibold text-[#1a1d2e]">{batchFiles.length} 个文件</div>
                <div className="text-[9px] text-[#8890aa] font-mono">{total}</div>
              </div>
              <button onClick={onDownloadAll}
                className="flex items-center gap-1 px-3 py-1.5 rounded-xl bg-[#5b6af0] text-white text-[11px] font-semibold hover:bg-[#4a58e0] transition-colors">
                <Download size={11}/>全部下载
              </button>
            </div>
          </>
        )}
      </div>
    </div>
  );
}

// ── Mobile batch bar ──────────────────────────────────────────────────────────

function MobileBatchBar({ files, onDownloadAll, onClear }: { files: SharedFile[]; onDownloadAll: () => void; onClear: () => void }) {
  if (files.length === 0) return null;
  return (
    <div className="fixed bottom-20 left-4 right-4 z-40">
      <div className="bg-[#1a1d2e] rounded-2xl px-4 py-3 flex items-center gap-3 shadow-[0_8px_32px_rgba(0,0,0,0.25)]">
        <div className="w-8 h-8 rounded-xl bg-[#5b6af0] flex items-center justify-center flex-shrink-0"><Layers size={15} className="text-white"/></div>
        <div className="flex-1 min-w-0">
          <div className="text-xs font-semibold text-white">已选 {files.length} 个文件</div>
          <div className="text-[10px] text-[#8890aa]">{formatBytes(files.reduce((s, f) => s + f.size, 0))}</div>
        </div>
        <button onClick={onClear} className="text-[#8890aa] hover:text-white p-1"><X size={14}/></button>
        <button onClick={onDownloadAll}
          className="flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-[#5b6af0] text-white text-xs font-semibold hover:bg-[#4a58e0] transition-colors whitespace-nowrap">
          <Download size={12}/>批量下载
        </button>
      </div>
    </div>
  );
}

// ── Private share chat ───────────────────────────────────────────────────────

interface PrivateShareWindowProps {
  peer: OnlineUser;
  messages: PrivateShareMessage[];
  uploadTasks: PrivateUploadTask[];
  loading: boolean;
  error: string | null;
  sending: boolean;
  sendError: string | null;
  onClose: () => void;
  onRetry: () => void;
  onUpload: (files: globalThis.File[]) => void;
  onSendText: (content: string) => Promise<boolean>;
  onDownload: (message: PrivateShareMessage) => void;
  onPreview: (message: PrivateShareMessage) => void;
  onDelete: (message: PrivateShareMessage) => void;
}

/**
 * 页面内聊天提醒栈。
 *
 * by AI.Coding
 */
function PrivateShareToastStack({ toasts, onOpen, onDismiss }: {
  toasts: PrivateToast[];
  onOpen: (peerUserId: string) => void;
  onDismiss: (toastId: string) => void;
}) {
  if (toasts.length === 0) return null;
  return (
    <div className="fixed top-5 right-5 z-[70] flex w-[min(22rem,calc(100vw-2rem))] flex-col gap-2">
      {toasts.map(toast => (
        <button
          key={toast.id}
          type="button"
          onClick={() => onOpen(toast.peerUserId)}
          className="w-full rounded-2xl border border-[#dde1ee] bg-white px-4 py-3 text-left shadow-[0_10px_32px_rgba(0,0,0,0.14)]"
        >
          <div className="flex items-start gap-3">
            <div className="mt-0.5 flex h-8 w-8 items-center justify-center rounded-xl bg-[#eef0fd] text-[#5b6af0]">
              <Bell size={15}/>
            </div>
            <div className="min-w-0 flex-1">
              <div className="text-sm font-bold text-[#1a1d2e]">{toast.peerDisplayName} 发来新消息</div>
              <div className="mt-0.5 truncate text-xs text-[#8890aa]">
                {toast.count} 条未读消息{toast.preview ? ` · ${toast.preview}` : ""}
              </div>
            </div>
            <span
              onClick={(event) => { event.stopPropagation(); onDismiss(toast.id); }}
              className="flex h-6 w-6 items-center justify-center rounded-lg text-[#8890aa] hover:bg-[#f0f2f7]"
            >
              <X size={13}/>
            </span>
          </div>
        </button>
      ))}
    </div>
  );
}

/**
 * 聊天聊天消息气泡，文本消息与文件消息共用左右布局。
 *
 * by AI.Coding
 */
function PrivateMessageBubble({ message, onDownload, onPreview, onDelete }: {
  message: PrivateShareMessage;
  onDownload: (message: PrivateShareMessage) => void;
  onPreview: (message: PrivateShareMessage) => void;
  onDelete: (message: PrivateShareMessage) => void;
}) {
  return (
    <div className={`flex ${message.mine ? "justify-end" : "justify-start"}`}>
      <div className={`max-w-[82%] ${message.mine ? "items-end" : "items-start"} flex flex-col gap-1`}>
        <div className="text-[10px] text-[#8890aa]">
          {message.mine ? "我" : message.senderDisplayName} · {formatRel(message.sentAt)}
        </div>
        {message.kind === "text" ? (
          <div className={`whitespace-pre-wrap break-words rounded-2xl border px-3 py-2.5 text-xs leading-5 text-[#1a1d2e] shadow-sm ${message.mine ? "border-[#dfe3ff] bg-[#eef0fd]" : "border-[#edf0f7] bg-white"}`}>
            {message.content}
          </div>
        ) : (
          <PrivateFileMessageBody message={message} onDownload={onDownload} onPreview={onPreview} onDelete={onDelete}/>
        )}
      </div>
    </div>
  );
}

/**
 * 聊天文件消息气泡内容。
 *
 * by AI.Coding
 */
function PrivateFileMessageBody({ message, onDownload, onPreview, onDelete }: {
  message: PrivateFileMessage;
  onDownload: (message: PrivateShareMessage) => void;
  onPreview: (message: PrivateShareMessage) => void;
  onDelete: (message: PrivateShareMessage) => void;
}) {
  const isImage = message.type === "images" && !!message.previewUrl;
  const canPreview = !!message.previewUrl;
  return (
    <div className={`rounded-2xl border px-3 py-2.5 shadow-sm ${message.mine ? "border-[#dfe3ff] bg-[#eef0fd]" : "border-[#edf0f7] bg-white"}`}>
      {isImage && (
        <button
          type="button"
          onClick={() => onPreview(message)}
          title="点击查看原图"
          className="mb-2 block w-full overflow-hidden rounded-xl bg-[#f5f6fa]"
        >
          <img
            src={message.previewUrl as string}
            alt={message.name}
            loading="lazy"
            className="max-h-48 w-full object-contain transition-transform duration-200 hover:scale-[1.01]"
          />
        </button>
      )}
      <div className="flex items-center gap-2.5">
        {!isImage && <FileIcon type={message.type} accent={message.accent} bg={message.bg} size={16}/>}
        <div className="min-w-0 flex-1">
          <div className="truncate text-xs font-bold text-[#1a1d2e]">{message.name}</div>
          <div className="mt-0.5 flex items-center gap-2 text-[10px] text-[#8890aa]">
            <span>{formatBytes(message.size)}</span>
            <span>{message.downloads} 次下载</span>
          </div>
        </div>
      </div>
      <div className="mt-2 flex justify-end gap-1.5">
        {canPreview && !isImage && (
          <button onClick={() => onPreview(message)} className="rounded-lg bg-white px-2 py-1 text-[10px] font-semibold text-[#5b6af0]">
            预览
          </button>
        )}
        <button onClick={() => onDownload(message)} className="flex items-center gap-1 rounded-lg bg-[#5b6af0] px-2 py-1 text-[10px] font-semibold text-white">
          <Download size={10}/>下载
        </button>
        {message.mine && (
          <button onClick={() => onDelete(message)} className="flex items-center gap-1 rounded-lg bg-rose-50 px-2 py-1 text-[10px] font-semibold text-rose-500">
            <Trash2 size={10}/>删除
          </button>
        )}
      </div>
    </div>
  );
}

/**
 * 聊天聊天窗口头部。
 *
 * by AI.Coding
 */
function PrivateShareHeader({ peer, onClose }: { peer: OnlineUser; onClose: () => void }) {
  return (
    <div className="flex items-center gap-3 border-b border-[#edf0f7] bg-white px-4 py-3">
      <div className="flex h-9 w-9 items-center justify-center rounded-full font-bold text-white"
        style={{ backgroundColor: `hsl(${peer.hue},60%,55%)` }}>
        {peer.initials}
      </div>
      <div className="min-w-0 flex-1">
        <div className="truncate text-sm font-bold text-[#1a1d2e]">{peer.name}</div>
        <div className="truncate text-[10px] text-[#8890aa]">{peer.ipAddress} · 聊天</div>
      </div>
      <button onClick={onClose} className="flex h-8 w-8 items-center justify-center rounded-xl bg-[#f0f2f7] text-[#8890aa] hover:text-[#1a1d2e]">
        <X size={15}/>
      </button>
    </div>
  );
}

/**
 * 聊天消息列表。
 *
 * by AI.Coding
 */
function PrivateShareMessageList({ messages, uploadTasks, loading, error, listRef, onRetry, onDownload, onPreview, onDelete }: {
  messages: PrivateShareMessage[];
  uploadTasks: PrivateUploadTask[];
  loading: boolean;
  error: string | null;
  listRef: React.RefObject<HTMLDivElement>;
  onRetry: () => void;
  onDownload: (message: PrivateShareMessage) => void;
  onPreview: (message: PrivateShareMessage) => void;
  onDelete: (message: PrivateShareMessage) => void;
}) {
  return (
    <div ref={listRef} className="flex-1 space-y-3 overflow-y-auto bg-[#f5f6fa] px-4 py-4">
      {loading && <div className="py-6 text-center text-xs text-[#8890aa]">正在加载会话消息...</div>}
      {error && <PrivateShareError error={error} onRetry={onRetry}/>}
      {!loading && !error && messages.length === 0 && (
        <div className="py-12 text-center text-xs text-[#8890aa]">暂无消息，发一条试试</div>
      )}
      {messages.map(message => (
        <PrivateMessageBubble key={message.key} message={message} onDownload={onDownload} onPreview={onPreview} onDelete={onDelete}/>
      ))}
      {uploadTasks.map(task => <PrivateUploadBubble key={task.id} task={task}/>)}
    </div>
  );
}

/**
 * 聊天消息错误块。
 *
 * by AI.Coding
 */
function PrivateShareError({ error, onRetry }: { error: string; onRetry: () => void }) {
  return (
    <div className="rounded-2xl border border-rose-100 bg-rose-50 px-3 py-2 text-xs text-rose-600">
      <div className="flex items-center gap-1.5"><AlertCircle size={13}/>{error}</div>
      <button onClick={onRetry} className="mt-2 font-semibold text-rose-700">重试</button>
    </div>
  );
}

/**
 * 聊天上传中的消息气泡。
 *
 * by AI.Coding
 */
function PrivateUploadBubble({ task }: { task: PrivateUploadTask }) {
  return (
    <div className="ml-auto max-w-[82%] rounded-2xl border border-[#dfe3ff] bg-[#eef0fd] px-3 py-2.5">
      <div className="truncate text-xs font-bold text-[#1a1d2e]">{task.name}</div>
      <div className="mt-2 h-1.5 rounded-full bg-white">
        <div className="h-1.5 rounded-full bg-[#5b6af0]" style={{ width: `${task.progress}%` }}/>
      </div>
      {task.error && <div className="mt-1 text-[10px] text-rose-500">{task.error}</div>}
    </div>
  );
}

/**
 * 聊天会话输入区，支持文本消息、附件上传和拖拽文件。
 *
 * by AI.Coding
 */
function PrivateShareComposer({ peer, onUpload, onSendText, sending, sendError }: {
  peer: OnlineUser;
  onUpload: (files: globalThis.File[]) => void;
  onSendText: (content: string) => Promise<boolean>;
  sending: boolean;
  sendError: string | null;
}) {
  const [text, setText] = useState("");
  const [over, setOver] = useState(false);
  const inputRef = useRef<HTMLInputElement>(null);
  const counter = useRef(0);

  const handleFiles = useCallback((files: FileList | null) => {
    if (!files || files.length === 0) return;
    onUpload(Array.from(files));
  }, [onUpload]);

  /**
   * 发送文本消息，成功后再清空输入框。
   *
   * by AI.Coding
   */
  const submit = useCallback(async () => {
    const content = text.trim();
    if (!content || sending) return;
    const sent = await onSendText(content);
    if (sent) setText("");
  }, [onSendText, sending, text]);

  return (
    <div className="border-t border-[#edf0f7] bg-white p-3">
      {sendError && (
        <div className="mb-2 flex items-center gap-1.5 text-[11px] text-rose-500">
          <AlertCircle size={12}/>{sendError}
        </div>
      )}
      <div
        onDragEnter={(e) => { e.preventDefault(); counter.current++; setOver(true); }}
        onDragOver={(e) => e.preventDefault()}
        onDragLeave={() => { counter.current--; if (counter.current === 0) setOver(false); }}
        onDrop={(e) => { e.preventDefault(); counter.current = 0; setOver(false); handleFiles(e.dataTransfer.files); }}
        className={`flex items-end gap-2 rounded-2xl border px-2 py-2 transition-colors ${over ? "border-[#5b6af0] bg-[#eef0fd]" : "border-[#dde1ee] bg-[#f8f9fc] focus-within:border-[#5b6af0]"}`}
      >
        <input ref={inputRef} type="file" multiple className="hidden"
          onChange={(e) => { handleFiles(e.target.files); e.target.value = ""; }}/>
        <button type="button" onClick={() => inputRef.current?.click()} title="发送文件"
          className="flex h-8 w-8 flex-shrink-0 items-center justify-center rounded-xl bg-white text-[#5b6af0] shadow-sm hover:bg-[#eef0fd]">
          <Plus size={15}/>
        </button>
        <textarea
          value={text}
          rows={1}
          maxLength={2000}
          onChange={(e) => setText(e.target.value)}
          onKeyDown={(e) => {
            // 中文输入法组合期间按 Enter 是选词，不应触发发送。
            if (e.key === "Enter" && !e.shiftKey && !e.nativeEvent.isComposing) {
              e.preventDefault();
              void submit();
            }
          }}
          placeholder={over ? "松开以发送文件" : "输入消息，Enter 发送，Shift+Enter 换行"}
          className="max-h-24 min-h-[2rem] flex-1 resize-none bg-transparent py-1 text-xs leading-5 text-[#1a1d2e] placeholder-[#8890aa] focus:outline-none"
        />
        <button type="button" onClick={() => void submit()} disabled={!text.trim() || sending}
          className="flex h-8 flex-shrink-0 items-center gap-1 rounded-xl bg-[#5b6af0] px-3 text-[11px] font-semibold text-white transition-colors hover:bg-[#4a58e0] disabled:cursor-not-allowed disabled:bg-[#c9cff7]">
          <Send size={12}/>{sending ? "发送中" : "发送"}
        </button>
      </div>
      <div className="mt-1.5 flex items-center justify-between px-1 text-[10px] text-[#8890aa]">
        <span className="truncate">拖拽文件到输入框可发送文件 · 仅 {peer.name} 与你可见</span>
        <span className="flex-shrink-0 tabular-nums">{text.length}/2000</span>
      </div>
    </div>
  );
}

/**
 * 聊天聊天窗口。
 *
 * by AI.Coding
 */
function PrivateShareWindow(props: PrivateShareWindowProps) {
  const { peer, messages, uploadTasks, loading, error, sending, sendError,
    onClose, onRetry, onUpload, onSendText, onDownload, onPreview, onDelete } = props;
  const listRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    // 新消息到达时滚动到底部，保持聊天窗口聚焦最近消息。
    listRef.current?.scrollTo({ top: listRef.current.scrollHeight, behavior: "smooth" });
  }, [messages.length, uploadTasks.length]);

  return (
    <div className="fixed inset-0 z-[60] flex items-center justify-center bg-black/35 p-0 backdrop-blur-sm md:p-6">
      <div className="flex h-full w-full flex-col bg-white shadow-[0_18px_60px_rgba(0,0,0,0.24)] md:h-[min(42rem,calc(100vh-3rem))] md:w-[min(42rem,calc(100vw-3rem))] md:rounded-3xl md:border md:border-[#dde1ee] md:overflow-hidden">
        <PrivateShareHeader peer={peer} onClose={onClose}/>
        <PrivateShareMessageList
          messages={messages}
          uploadTasks={uploadTasks}
          loading={loading}
          error={error}
          listRef={listRef}
          onRetry={onRetry}
          onDownload={onDownload}
          onPreview={onPreview}
          onDelete={onDelete}
        />
        <PrivateShareComposer
          peer={peer}
          onUpload={onUpload}
          onSendText={onSendText}
          sending={sending}
          sendError={sendError}
        />
      </div>
    </div>
  );
}

// ── Mobile users sheet ────────────────────────────────────────────────────────

interface UserEditControls {
  editingUserId: string | null;
  remarkDraft: string;
  remarkSaving: boolean;
  remarkError: string | null;
  onStartEdit: (user: OnlineUser) => void;
  onChangeDraft: (value: string) => void;
  onSaveRemark: () => void;
  onCancelEdit: () => void;
}

interface OnlineUsersProps extends UserEditControls {
  users: OnlineUser[];
  userError: string | null;
  onOpenPrivateShare: (user: OnlineUser) => void;
}

/**
 * 在线用户备注编辑行。
 *
 * by AI.Coding
 */
function OnlineUserEditRow({
  user,
  remarkDraft,
  remarkSaving,
  remarkError,
  rowPadding,
  onChangeDraft,
  onSaveRemark,
  onCancelEdit,
}: {
  user: OnlineUser;
  remarkDraft: string;
  remarkSaving: boolean;
  remarkError: string | null;
  rowPadding: string;
  onChangeDraft: (value: string) => void;
  onSaveRemark: () => void;
  onCancelEdit: () => void;
}) {
  return (
    <div className={`flex flex-col gap-1.5 ${rowPadding} rounded-xl bg-[#f5f6fa]`}>
      <div className="flex items-center gap-2">
        <input
          autoFocus
          value={remarkDraft}
          maxLength={REMARK_MAX_LENGTH}
          onChange={(e) => onChangeDraft(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === "Enter") onSaveRemark();
            if (e.key === "Escape") onCancelEdit();
          }}
          placeholder={user.ipAddress}
          className="min-w-0 flex-1 rounded-lg border border-[#dde1ee] bg-white px-2.5 py-1.5 text-xs font-semibold text-[#1a1d2e] outline-none focus:border-[#5b6af0]"
        />
        <button type="button" onClick={onSaveRemark} disabled={remarkSaving}
          className="w-7 h-7 rounded-lg bg-[#5b6af0] text-white flex items-center justify-center disabled:opacity-50" title="保存备注">
          <Check size={13}/>
        </button>
        <button type="button" onClick={onCancelEdit} disabled={remarkSaving}
          className="w-7 h-7 rounded-lg bg-white text-[#8890aa] flex items-center justify-center border border-[#dde1ee] disabled:opacity-50" title="取消编辑">
          <X size={13}/>
        </button>
      </div>
      {remarkError && <div className="text-[10px] text-rose-500 px-1">{remarkError}</div>}
    </div>
  );
}

/**
 * 用户头像、在线状态点和未读角标。
 *
 * by AI.Coding
 */
function OnlineUserAvatar({ user, avatarSize }: { user: OnlineUser; avatarSize: string }) {
  return (
    <div className="relative flex-shrink-0">
      <div className={`${avatarSize} rounded-full flex items-center justify-center font-bold text-white`}
        style={{ backgroundColor: `hsl(${user.hue},60%,55%)` }}>{user.initials}</div>
      <div className={`absolute -bottom-0.5 -right-0.5 w-2.5 h-2.5 rounded-full border-2 border-white ${user.status === "active" ? "bg-emerald-400" : "bg-slate-300"}`}/>
      {!!user.unreadPrivateCount && (
        <div className="absolute -top-1.5 -right-1.5 min-w-4 h-4 rounded-full bg-rose-500 px-1 text-[9px] font-bold leading-4 text-white shadow-sm">
          {user.unreadPrivateCount > 99 ? "99+" : user.unreadPrivateCount}
        </div>
      )}
    </div>
  );
}

/**
 * 用户状态尾标。
 *
 * by AI.Coding
 */
function OnlineUserStatusBadge({ user, editable }: { user: OnlineUser; editable: boolean }) {
  if (editable) {
    return (
      <span className="flex items-center gap-1 text-[10px] font-medium px-2 py-0.5 rounded-full bg-[#eef0fd] text-[#5b6af0]">
        <Pencil size={10}/>我
      </span>
    );
  }
  if (user.status === "offline") {
    return (
      <span className="flex items-center gap-1 text-[10px] font-medium px-2 py-0.5 rounded-full bg-slate-100 text-slate-500">
        <Clock size={10}/>离线
      </span>
    );
  }
  return (
    <span className="flex items-center gap-1 text-[10px] font-medium px-2 py-0.5 rounded-full bg-emerald-50 text-emerald-600">
      <MoreVertical size={10}/>在线
    </span>
  );
}

/**
 * 用户行，包含当前用户备注编辑入口。
 *
 * by AI.Coding
 */
function OnlineUserItem({
  user,
  editing,
  remarkDraft,
  remarkSaving,
  remarkError,
  compact = false,
  openOnSingleClick = false,
  onStartEdit,
  onChangeDraft,
  onSaveRemark,
  onCancelEdit,
  onOpenPrivateShare,
}: {
  user: OnlineUser;
  editing: boolean;
  remarkDraft: string;
  remarkSaving: boolean;
  remarkError: string | null;
  compact?: boolean;
  openOnSingleClick?: boolean;
  onStartEdit: (user: OnlineUser) => void;
  onChangeDraft: (value: string) => void;
  onSaveRemark: () => void;
  onCancelEdit: () => void;
  onOpenPrivateShare: (user: OnlineUser) => void;
}) {
  const editable = user.current;
  const rowPadding = compact ? "px-2 py-2" : "px-2 py-2.5";
  const avatarSize = compact ? "w-8 h-8 text-xs" : "w-9 h-9 text-sm";

  if (editing) {
    return (
      <OnlineUserEditRow
        user={user}
        remarkDraft={remarkDraft}
        remarkSaving={remarkSaving}
        remarkError={remarkError}
        rowPadding={rowPadding}
        onChangeDraft={onChangeDraft}
        onSaveRemark={onSaveRemark}
        onCancelEdit={onCancelEdit}
      />
    );
  }

  return (
    <button
      type="button"
      onClick={() => {
        if (editable) {
          onStartEdit(user);
        } else if (openOnSingleClick) {
          onOpenPrivateShare(user);
        }
      }}
      onDoubleClick={() => {
        if (!editable) onOpenPrivateShare(user);
      }}
      title={editable ? "点击修改备注" : openOnSingleClick ? "点击打开聊天" : "双击打开聊天"}
      className={`w-full flex items-center gap-2.5 ${rowPadding} rounded-xl text-left transition-colors ${editable ? "hover:bg-[#eef0fd] cursor-pointer" : "hover:bg-[#f5f6fa] cursor-pointer"}`}
    >
      <OnlineUserAvatar user={user} avatarSize={avatarSize}/>
      <div className="flex-1 min-w-0">
        <div className={`${compact ? "text-xs" : "text-sm"} font-semibold text-[#1a1d2e] truncate`}>{user.name}</div>
        <div className={`${compact ? "text-[10px]" : "text-xs"} text-[#8890aa] truncate`}>
          {user.filesShared} 个文件 · {user.ipAddress}
        </div>
      </div>
      <OnlineUserStatusBadge user={user} editable={editable}/>
    </button>
  );
}

function MobileUsersSheet({ users, userError, onOpenPrivateShare, onClose, ...editControls }: OnlineUsersProps & { onClose: () => void }) {
  const activeCount = users.filter(user => user.status === "active").length;
  return (
    <div className="fixed inset-0 z-50 flex flex-col justify-end">
      <div className="absolute inset-0 bg-black/30 backdrop-blur-sm" onClick={onClose}/>
      <div className="relative bg-white rounded-t-3xl shadow-xl max-h-[70vh] flex flex-col">
        <div className="flex items-center justify-between px-5 py-4 border-b border-[#f0f2f7]">
          <div className="flex items-center gap-2">
            <Users size={16} className="text-[#5b6af0]"/>
            <span className="text-sm font-bold text-[#1a1d2e]">用户列表</span>
            <span className="text-[10px] font-semibold px-2 py-0.5 rounded-full bg-emerald-50 text-emerald-600 border border-emerald-100">
              {activeCount} 在线
            </span>
          </div>
          <button onClick={onClose} className="w-8 h-8 rounded-full bg-[#f0f2f7] flex items-center justify-center text-[#8890aa]"><X size={15}/></button>
        </div>
        <div className="overflow-y-auto p-4 flex flex-col gap-1">
          {userError && <div className="px-2 py-1 text-xs text-rose-500">{userError}</div>}
          {users.length === 0 && !userError && <div className="px-2 py-8 text-center text-xs text-[#8890aa]">暂无用户</div>}
          {users.map(u => (
            <OnlineUserItem
              key={u.id}
              user={u}
              editing={editControls.editingUserId === u.id}
              openOnSingleClick
              onOpenPrivateShare={(user) => { onOpenPrivateShare(user); onClose(); }}
              {...editControls}
            />
          ))}
        </div>
      </div>
    </div>
  );
}

// ── Desktop right panel ───────────────────────────────────────────────────────

function RightPanelExpanded({ users, userError, uploadTasks, onUpload, onCollapse, onOpenPrivateShare, ...editControls }: OnlineUsersProps & {
  uploadTasks: UploadTask[];
  onUpload: (files: globalThis.File[]) => void; onCollapse: () => void;
}) {
  const [over, setOver] = useState(false);
  const counter = useRef(0);
  const inputRef = useRef<HTMLInputElement>(null);
  const activeCount = users.filter(user => user.status === "active").length;

  const handleFiles = useCallback((files: FileList | null) => {
    if (!files || files.length === 0) return;
    onUpload(Array.from(files));
  }, [onUpload]);

  return (
    <div className="w-64 flex-shrink-0 bg-white rounded-3xl shadow-[0_4px_32px_rgba(0,0,0,0.08)] flex flex-col overflow-hidden">
      <div className="flex items-center gap-2 px-4 py-4 border-b border-[#f0f2f7]">
        <div className="w-7 h-7 rounded-lg bg-[#eef0fd] flex items-center justify-center"><Users size={14} className="text-[#5b6af0]"/></div>
        <span className="text-sm font-bold text-[#1a1d2e]">用户列表</span>
        <span className="ml-auto text-[10px] font-semibold px-2 py-0.5 rounded-full bg-emerald-50 text-emerald-600 border border-emerald-100">
          {activeCount} 在线
        </span>
        <button onClick={onCollapse} className="ml-1 w-6 h-6 flex items-center justify-center rounded-lg hover:bg-[#f0f2f7] text-[#8890aa] hover:text-[#1a1d2e] transition-colors">
          <ChevronRight size={14}/>
        </button>
      </div>

      <div className="flex-1 overflow-y-auto py-3 px-3 [&::-webkit-scrollbar]:w-1 [&::-webkit-scrollbar-thumb]:bg-[#e0e4ef] [&::-webkit-scrollbar-thumb]:rounded-full">
        <div className="mb-1 px-2">
          <div className="text-[9px] font-bold uppercase tracking-widest text-[#b0b8cc] pb-1">全部用户</div>
          {userError && <div className="px-2 py-1 text-[10px] text-rose-500">{userError}</div>}
          {users.length === 0 && !userError && <div className="px-2 py-8 text-center text-[10px] text-[#8890aa]">暂无用户</div>}
          {users.map(u => (
            <OnlineUserItem
              key={u.id}
              user={u}
              compact
              editing={editControls.editingUserId === u.id}
              onOpenPrivateShare={onOpenPrivateShare}
              {...editControls}
            />
          ))}
        </div>
      </div>

      <div className="p-3 border-t border-[#f0f2f7] h-36 flex flex-col">
        <div className="flex items-center gap-1.5 mb-2">
          <Upload size={12} className="text-[#8890aa]"/>
          <span className="text-[10px] font-bold text-[#8890aa] uppercase tracking-wide">上传文件</span>
        </div>
        <div
          onDragEnter={(e) => { e.preventDefault(); counter.current++; setOver(true); }}
          onDragOver={(e) => e.preventDefault()}
          onDragLeave={() => { counter.current--; if (counter.current === 0) setOver(false); }}
          onDrop={(e) => { e.preventDefault(); counter.current = 0; setOver(false); if (!e.dataTransfer.getData("fileId")) handleFiles(e.dataTransfer.files); }}
          onClick={() => inputRef.current?.click()}
          className={`flex-1 flex flex-col items-center justify-center gap-2 rounded-2xl cursor-pointer transition-all duration-200 select-none
            ${over ? "bg-[#eef0fd] border-2 border-[#5b6af0] border-solid" : "bg-[#f5f6fa] border-2 border-dashed border-[#dde1ee] hover:border-[#5b6af0] hover:bg-[#f0f2ff]"}`}>
          <input ref={inputRef} type="file" multiple className="hidden" onChange={(e) => handleFiles(e.target.files)}/>
          <div className={`w-9 h-9 rounded-xl flex items-center justify-center transition-colors ${over ? "bg-[#5b6af0]" : "bg-white shadow-sm"}`}>
            <Upload size={16} className={over ? "text-white" : "text-[#5b6af0]"}/>
          </div>
          <div className="text-center">
            <div className={`text-xs font-semibold ${over ? "text-[#5b6af0]" : "text-[#1a1d2e]"}`}>{over ? "松开以上传" : "拖拽或点击上传"}</div>
            <div className="text-[10px] text-[#8890aa] mt-0.5">支持任意格式</div>
          </div>
        </div>
      </div>

      {uploadTasks.length > 0 && (
        <div className="px-3 pb-3 flex flex-col gap-1.5">
          {uploadTasks.map(t => (
            <div key={t.id} className="bg-[#f5f6fa] rounded-xl px-3 py-2">
              <div className="flex items-center justify-between mb-1">
                <span className="text-[10px] font-semibold text-[#1a1d2e] truncate">{t.name}</span>
                {t.status === "done" ? <CheckCircle2 size={12} className="text-emerald-500 flex-shrink-0"/> : t.status === "error" ? <X size={12} className="text-rose-500 flex-shrink-0"/> : <Clock size={12} className="text-[#5b6af0] flex-shrink-0 animate-spin"/>}
              </div>
              <div className="w-full bg-[#e0e4ef] rounded-full h-1">
                <div className="h-1 rounded-full transition-all duration-300" style={{ width: `${t.progress}%`, backgroundColor: t.status === "done" ? "#10b981" : t.status === "error" ? "#ef4444" : "#5b6af0" }}/>
              </div>
              {t.error && <div className="mt-1 text-[9px] text-rose-500 truncate">{t.error}</div>}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}

function RightPanelCollapsed({ users, onExpand, onUploadClick }: { users: OnlineUser[]; onExpand: () => void; onUploadClick: () => void }) {
  return (
    <div className="w-14 flex-shrink-0 flex flex-col items-center gap-2 py-4">
      <button onClick={onExpand} className="w-9 h-9 rounded-xl bg-white shadow-[0_2px_12px_rgba(0,0,0,0.08)] flex items-center justify-center text-[#8890aa] hover:text-[#5b6af0] transition-all mb-1">
        <Users size={16}/>
      </button>
      <div className="flex flex-col items-center gap-1.5 flex-1 overflow-y-auto [&::-webkit-scrollbar]:hidden">
        {users.map(u => (
          <div key={u.id} className="relative flex-shrink-0" title={u.name}>
            <div className="w-9 h-9 rounded-full flex items-center justify-center text-[11px] font-bold text-white shadow-sm"
              style={{ backgroundColor: `hsl(${u.hue},60%,55%)` }}>{u.initials}</div>
            <div className={`absolute -bottom-0.5 -right-0.5 w-2.5 h-2.5 rounded-full border-2 border-[#f0f2f7] ${u.status === "active" ? "bg-emerald-400" : "bg-slate-300"}`}/>
            {!!u.unreadPrivateCount && (
              <div className="absolute -top-1.5 -right-1.5 min-w-4 h-4 rounded-full bg-rose-500 px-1 text-[9px] font-bold leading-4 text-white shadow-sm">
                {u.unreadPrivateCount > 99 ? "99+" : u.unreadPrivateCount}
              </div>
            )}
          </div>
        ))}
      </div>
      <button onClick={onUploadClick} className="w-10 h-10 rounded-2xl bg-[#5b6af0] flex items-center justify-center shadow-[0_4px_16px_rgba(91,106,240,0.35)] hover:bg-[#4a58e0] transition-all mt-1">
        <Upload size={16} className="text-white"/>
      </button>
    </div>
  );
}

// ── Main App ─────────────────────────────────────────────────────────────────

export default function App() {
  const isMobile = useIsMobile();

  const [search, setSearch] = useState("");
  const [category, setCategory] = useState<Category>("all");
  const [files, setFiles] = useState<SharedFile[]>([]);
  const [fileError, setFileError] = useState<string | null>(null);
  const [uploadTasks, setUploadTasks] = useState<UploadTask[]>([]);
  const [collapsed, setCollapsed] = useState(false);
  const [showUsers, setShowUsers] = useState(false);
  const [previewFile, setPreviewFile] = useState<SharedFile | null>(null);
  const [users, setUsers] = useState<OnlineUser[]>([]);
  const [currentUser, setCurrentUser] = useState<OnlineUser | null>(null);
  const [userError, setUserError] = useState<string | null>(null);
  const [editingUserId, setEditingUserId] = useState<string | null>(null);
  const [remarkDraft, setRemarkDraft] = useState("");
  const [remarkSaving, setRemarkSaving] = useState(false);
  const [remarkError, setRemarkError] = useState<string | null>(null);
  const [privateConversations, setPrivateConversations] = useState<PrivateConversation[]>([]);
  const [activePrivatePeer, setActivePrivatePeer] = useState<OnlineUser | null>(null);
  const [privateMessages, setPrivateMessages] = useState<PrivateShareMessage[]>([]);
  const [privateLoading, setPrivateLoading] = useState(false);
  const [privateMessageError, setPrivateMessageError] = useState<string | null>(null);
  const [privateSending, setPrivateSending] = useState(false);
  const [privateSendError, setPrivateSendError] = useState<string | null>(null);
  const [privateUploadTasks, setPrivateUploadTasks] = useState<PrivateUploadTask[]>([]);
  const [privateToasts, setPrivateToasts] = useState<PrivateToast[]>([]);

  const [isFileDragging, setIsFileDragging] = useState(false);
  const [batchFiles, setBatchFiles] = useState<SharedFile[]>([]);
  const draggedFileRef = useRef<SharedFile | null>(null);
  const collapsedInputRef = useRef<HTMLInputElement>(null);
  const mobileInputRef = useRef<HTMLInputElement>(null);
  const fileRefreshInFlightRef = useRef(false);
  const userRefreshInFlightRef = useRef(false);
  const privateConversationInFlightRef = useRef(false);
  const privateMessagesInFlightRef = useRef(false);
  const activePrivatePeerRef = useRef<OnlineUser | null>(null);
  const privateConversationsRef = useRef<PrivateConversation[]>([]);
  const usersRef = useRef<OnlineUser[]>([]);
  const currentUserRef = useRef<OnlineUser | null>(null);
  const chatSocketRef = useRef<WebSocket | null>(null);
  const chatReconnectTimerRef = useRef<number | null>(null);
  const chatReconnectDelayRef = useRef(CHAT_RECONNECT_MIN_MS);
  const chatPingTimerRef = useRef<number | null>(null);
  const chatSendResolversRef = useRef(new Map<string, (result: ChatSendResult) => void>());

  const filtered = files.filter(f => {
    const matchCat = category === "all" || f.type === category;
    const matchSearch = f.name.toLowerCase().includes(search.toLowerCase()) || f.uploader.toLowerCase().includes(search.toLowerCase());
    return matchCat && matchSearch;
  });

  const counts: Record<Category, number> = {
    all: files.length,
    images:    files.filter(f => f.type === "images").length,
    documents: files.filter(f => f.type === "documents").length,
    videos:    files.filter(f => f.type === "videos").length,
    archives:  files.filter(f => f.type === "archives").length,
    others:    files.filter(f => f.type === "others").length,
  };
  const privateUnreadByPeer = new Map(privateConversations.map(item => [item.peerUserId, item.unreadCount]));
  const fileCountByUploaderIp = files.reduce((counts, file) => {
    if (!file.uploaderIpAddress) return counts;
    // 用户列表文件数按后端返回的上传者 IP 聚合，避免继续显示固定的 0。
    counts.set(file.uploaderIpAddress, (counts.get(file.uploaderIpAddress) ?? 0) + 1);
    return counts;
  }, new Map<string, number>());
  const usersWithPrivateUnread = users.map(user => ({
    ...user,
    filesShared: fileCountByUploaderIp.get(user.ipAddress) ?? 0,
    unreadPrivateCount: privateUnreadByPeer.get(user.id) ?? 0,
  }));
  const activeUserCount = usersWithPrivateUnread.filter(user => user.status === "active").length;

  useEffect(() => {
    activePrivatePeerRef.current = activePrivatePeer;
  }, [activePrivatePeer]);

  useEffect(() => {
    privateConversationsRef.current = privateConversations;
  }, [privateConversations]);

  useEffect(() => {
    usersRef.current = users;
  }, [users]);

  useEffect(() => {
    currentUserRef.current = currentUser;
  }, [currentUser]);

  const refreshOnlineUsers = useCallback(async () => {
    const onlineUsers = await fetchOnlineUsers();
    // 用户列表完全来自后端接口，接口失败时不回退到 mock 数据。
    setUsers(onlineUsers.map(toOnlineUser));
    setUserError(null);
  }, []);

  const refreshFiles = useCallback(async () => {
    try {
      const apiFiles = await fetchFiles();
      // 文件展示数据源只来自后端接口，接口失败时不回退到本地 mock。
      setFiles(apiFiles.map(toSharedFile));
      setFileError(null);
    } catch (error) {
      setFiles([]);
      setFileError(error instanceof Error ? error.message : "文件列表加载失败");
    }
  }, []);

  /**
   * 生成聊天未读提醒。
   *
   * by AI.Coding
   */
  const pushPrivateUnreadToasts = useCallback((nextConversations: PrivateConversation[]) => {
    const previous = new Map(privateConversationsRef.current.map(item => [item.peerUserId, item.unreadCount]));
    const activePeerId = activePrivatePeerRef.current?.id;
    nextConversations.forEach(conversation => {
      const previousCount = previous.get(conversation.peerUserId) ?? 0;
      if (conversation.unreadCount <= previousCount || conversation.peerUserId === activePeerId) return;
      const id = `${conversation.peerUserId}-${Date.now()}-${Math.random().toString(36).slice(2)}`;
      setPrivateToasts(prev => [{
        id,
        peerUserId: conversation.peerUserId,
        peerDisplayName: conversation.peerDisplayName,
        count: conversation.unreadCount,
        preview: conversation.lastMessagePreview ?? conversation.lastFileName,
      }, ...prev].slice(0, 3));
    });
  }, []);

  /**
   * 轮询刷新聊天会话摘要。
   *
   * by AI.Coding
   */
  const refreshPrivateConversations = useCallback(async () => {
    const apiConversations = await fetchPrivateConversations();
    const nextConversations = apiConversations.map(toPrivateConversation);
    pushPrivateUnreadToasts(nextConversations);
    setPrivateConversations(nextConversations);
  }, [pushPrivateUnreadToasts]);

  useEffect(() => {
    let disposed = false;

    /**
     * 轮询刷新共享文件列表。
     *
     * by AI.Coding
     */
    const refreshFilesSafely = async () => {
      if (disposed || fileRefreshInFlightRef.current) return;
      fileRefreshInFlightRef.current = true;
      try {
        // 文件列表需要固定 5 秒更新一次，请求未完成时跳过本轮避免堆积。
        await refreshFiles();
      } finally {
        fileRefreshInFlightRef.current = false;
      }
    };

    refreshFilesSafely();
    const fileRefreshTimer = window.setInterval(refreshFilesSafely, LIST_REFRESH_INTERVAL_MS);
    return () => {
      disposed = true;
      window.clearInterval(fileRefreshTimer);
    };
  }, [refreshFiles]);

  useEffect(() => {
    let disposed = false;

    /**
     * 轮询刷新用户列表。
     *
     * by AI.Coding
     */
    const refreshUsersSafely = async () => {
      if (disposed || userRefreshInFlightRef.current) return;
      userRefreshInFlightRef.current = true;
      try {
        // 用户列表独立于心跳固定 5 秒更新一次，确保备注和上下线状态及时显示。
        await refreshOnlineUsers();
      } catch (error) {
        if (!disposed) {
          setUsers([]);
          setUserError(error instanceof Error ? error.message : "用户列表加载失败");
        }
      } finally {
        userRefreshInFlightRef.current = false;
      }
    };

    refreshUsersSafely();
    const userRefreshTimer = window.setInterval(refreshUsersSafely, LIST_REFRESH_INTERVAL_MS);
    return () => {
      disposed = true;
      window.clearInterval(userRefreshTimer);
    };
  }, [refreshOnlineUsers]);

  useEffect(() => {
    let disposed = false;

    /**
     * 轮询刷新聊天摘要，供未读角标和页面内提醒使用。
     *
     * by AI.Coding
     */
    const refreshPrivateConversationsSafely = async () => {
      if (disposed || privateConversationInFlightRef.current) return;
      privateConversationInFlightRef.current = true;
      try {
        await refreshPrivateConversations();
      } catch {
        // 聊天摘要失败不影响公共文件和在线用户主流程，下一轮继续重试。
      } finally {
        privateConversationInFlightRef.current = false;
      }
    };

    refreshPrivateConversationsSafely();
    const privateConversationTimer = window.setInterval(refreshPrivateConversationsSafely, LIST_REFRESH_INTERVAL_MS);
    return () => {
      disposed = true;
      window.clearInterval(privateConversationTimer);
    };
  }, [refreshPrivateConversations]);

  useEffect(() => {
    let disposed = false;

    const refreshCurrentAndOnlineUsers = async () => {
      try {
        const current = await fetchCurrentUser();
        if (disposed) return;
        setCurrentUser(toOnlineUser(current));

        const heartbeatUser = await sendHeartbeat();
        if (disposed) return;
        setCurrentUser(toOnlineUser(heartbeatUser));

        await refreshOnlineUsers();
      } catch (error) {
        if (disposed) return;
        // 用户接口失败时保持文件列表可用，并等待下一个心跳周期继续重试。
        setUsers([]);
        setUserError(error instanceof Error ? error.message : "用户列表加载失败");
      }
    };

    refreshCurrentAndOnlineUsers();
    const heartbeatTimer = window.setInterval(async () => {
      try {
        const heartbeatUser = await sendHeartbeat();
        if (disposed) return;
        setCurrentUser(toOnlineUser(heartbeatUser));
        await refreshOnlineUsers();
      } catch (error) {
        if (disposed) return;
        setUserError(error instanceof Error ? error.message : "心跳失败，正在重试");
      }
    }, HEARTBEAT_INTERVAL_MS);

    return () => {
      disposed = true;
      window.clearInterval(heartbeatTimer);
    };
  }, [refreshOnlineUsers]);

  const startEditUser = useCallback((user: OnlineUser) => {
    if (!user.current) return;
    // 备注编辑只针对当前 IP 用户，空字符串表示保存时清空备注。
    setEditingUserId(user.id);
    setRemarkDraft(user.remarkName ?? "");
    setRemarkError(null);
  }, []);

  const cancelRemarkEdit = useCallback(() => {
    setEditingUserId(null);
    setRemarkDraft("");
    setRemarkError(null);
  }, []);

  const saveCurrentUserRemark = useCallback(async () => {
    if (remarkDraft.trim().length > REMARK_MAX_LENGTH) {
      setRemarkError(`备注名不能超过 ${REMARK_MAX_LENGTH} 个字符`);
      return;
    }
    try {
      setRemarkSaving(true);
      setRemarkError(null);
      const updatedUser = await updateCurrentUserRemark(remarkDraft);
      setCurrentUser(toOnlineUser(updatedUser));
      await refreshOnlineUsers();
      setEditingUserId(null);
      setRemarkDraft("");
    } catch (error) {
      setRemarkError(error instanceof Error ? error.message : "备注保存失败");
    } finally {
      setRemarkSaving(false);
    }
  }, [refreshOnlineUsers, remarkDraft]);

  const userEditControls: UserEditControls = {
    editingUserId,
    remarkDraft,
    remarkSaving,
    remarkError,
    onStartEdit: startEditUser,
    onChangeDraft: setRemarkDraft,
    onSaveRemark: saveCurrentUserRemark,
    onCancelEdit: cancelRemarkEdit,
  };

  /**
   * 加载聊天会话消息，并在需要时清零未读。
   *
   * by AI.Coding
   */
  const loadPrivateMessages = useCallback(async (peerUserId: string, markRead: boolean) => {
    if (privateMessagesInFlightRef.current) return;
    privateMessagesInFlightRef.current = true;
    try {
      setPrivateLoading(true);
      setPrivateMessageError(null);
      const apiMessages = await fetchPrivateConversationMessages(peerUserId);
      const history = apiMessages.map(toPrivateShareMessage);
      // 历史加载期间可能已有 WebSocket 实时消息到达，合并去重避免被覆盖。
      setPrivateMessages(prev => {
        const merged = [...history];
        prev.forEach(item => {
          if (!merged.some(existing => existing.key === item.key)) {
            merged.push(item);
          }
        });
        return merged;
      });
      if (markRead) {
        await markPrivateConversationRead(peerUserId);
        setPrivateConversations(prev => prev.map(item => item.peerUserId === peerUserId ? { ...item, unreadCount: 0 } : item));
      }
    } catch (error) {
      setPrivateMessageError(error instanceof Error ? error.message : "聊天消息加载失败");
    } finally {
      setPrivateLoading(false);
      privateMessagesInFlightRef.current = false;
    }
  }, []);

  /**
   * 通过 WebSocket 长连接发送 JSON 控制指令。
   *
   * by AI.Coding
   */
  const sendChatPayload = useCallback((payload: object) => {
    const socket = chatSocketRef.current;
    if (!socket || socket.readyState !== WebSocket.OPEN) return false;
    socket.send(JSON.stringify(payload));
    return true;
  }, []);

  /**
   * 处理 WebSocket 推送：实时消息、发送回执、已读回执与错误。
   *
   * by AI.Coding
   */
  const handleChatEnvelope = useCallback((envelope: ChatSocketEnvelope) => {
    if (envelope.type === "message" && envelope.message) {
      const message = toPrivateShareMessage(envelope.message);
      const activePeerId = activePrivatePeerRef.current?.id;
      const peerId = message.mine ? message.receiverUserId : message.senderUserId;
      if (activePeerId && peerId === activePeerId) {
        setPrivateMessages(prev => prev.some(item => item.key === message.key) ? prev : [...prev, message]);
        if (!message.mine) {
          // 会话打开期间收到消息立即上报已读，服务端同步更新历史状态。
          sendChatPayload({ type: "read", peerUserId: Number(peerId) });
        }
      } else if (!message.mine) {
        // 会话未打开时刷新摘要，触发未读角标与页面内提醒。
        void refreshPrivateConversations();
      }
      return;
    }

    if (envelope.type === "sent" && envelope.message) {
      if (envelope.clientMessageId) {
        const resolver = chatSendResolversRef.current.get(envelope.clientMessageId);
        if (resolver) {
          chatSendResolversRef.current.delete(envelope.clientMessageId);
          resolver({ ok: true });
        }
      }
      const message = toPrivateShareMessage(envelope.message);
      const activePeerId = activePrivatePeerRef.current?.id;
      if (activePeerId && message.receiverUserId === activePeerId) {
        setPrivateMessages(prev => prev.some(item => item.key === message.key) ? prev : [...prev, message]);
      }
      void refreshPrivateConversations();
      return;
    }

    if (envelope.type === "read") {
      const readerUserId = envelope.readerUserId == null ? null : String(envelope.readerUserId);
      const peerUserId = envelope.peerUserId == null ? null : String(envelope.peerUserId);
      if (readerUserId && currentUserRef.current?.id === readerUserId && peerUserId) {
        setPrivateConversations(prev => prev.map(item =>
          item.peerUserId === peerUserId ? { ...item, unreadCount: 0 } : item));
      }
      const activePeerId = activePrivatePeerRef.current?.id;
      if (activePeerId && readerUserId === activePeerId) {
        setPrivateMessages(prev => prev.map(item =>
          item.mine && item.receiverUserId === activePeerId ? { ...item, read: true } : item));
      }
      return;
    }

    if (envelope.type === "error") {
      if (envelope.clientMessageId) {
        const resolver = chatSendResolversRef.current.get(envelope.clientMessageId);
        if (resolver) {
          chatSendResolversRef.current.delete(envelope.clientMessageId);
          resolver({ ok: false, error: envelope.error ?? "消息发送失败" });
        }
      }
      setPrivateSendError(envelope.error ?? "消息发送失败");
    }
  }, [refreshPrivateConversations, sendChatPayload]);

  /**
   * 通过长连接发送文本，等待服务端 sent 回执。
   *
   * by AI.Coding
   */
  const sendTextViaChatSocket = useCallback((peerUserId: string, content: string): Promise<ChatSendResult> => {
    const socket = chatSocketRef.current;
    if (!socket || socket.readyState !== WebSocket.OPEN) {
      return Promise.resolve({ ok: false, error: "实时连接未就绪", transportError: true });
    }
    const clientMessageId = `${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
    return new Promise(resolve => {
      chatSendResolversRef.current.set(clientMessageId, resolve);
      socket.send(JSON.stringify({ type: "send", peerUserId: Number(peerUserId), content, clientMessageId }));
      window.setTimeout(() => {
        const pending = chatSendResolversRef.current.get(clientMessageId);
        if (!pending) return;
        chatSendResolversRef.current.delete(clientMessageId);
        pending({ ok: false, error: "消息发送超时", transportError: true });
      }, CHAT_SEND_TIMEOUT_MS);
    });
  }, []);

  useEffect(() => {
    let disposed = false;

    /**
     * 建立聊天长连接，支持指数退避重连。
     *
     * by AI.Coding
     */
    const connect = () => {
      if (disposed) return;
      const protocol = window.location.protocol === "https:" ? "wss:" : "ws:";
      const socket = new WebSocket(`${protocol}//${window.location.host}${CHAT_SOCKET_PATH}`);
      chatSocketRef.current = socket;

      socket.onopen = () => {
        if (disposed) {
          socket.close();
          return;
        }
        chatReconnectDelayRef.current = CHAT_RECONNECT_MIN_MS;
        // 重连后补齐当前会话历史，补上断线期间漏收的消息。
        const peer = activePrivatePeerRef.current;
        if (peer) void loadPrivateMessages(peer.id, true);
        void refreshPrivateConversations();
        if (chatPingTimerRef.current != null) window.clearInterval(chatPingTimerRef.current);
        chatPingTimerRef.current = window.setInterval(() => {
          if (socket.readyState === WebSocket.OPEN) {
            socket.send(JSON.stringify({ type: "ping" }));
          }
        }, CHAT_PING_INTERVAL_MS);
      };

      socket.onmessage = (event) => {
        try {
          handleChatEnvelope(JSON.parse(event.data) as ChatSocketEnvelope);
        } catch {
          // 忽略无法解析的推送，保持连接继续可用。
        }
      };

      socket.onclose = (event) => {
        if (chatPingTimerRef.current != null) {
          window.clearInterval(chatPingTimerRef.current);
          chatPingTimerRef.current = null;
        }
        chatSendResolversRef.current.forEach(resolve =>
          resolve({ ok: false, error: "连接已断开", transportError: true }));
        chatSendResolversRef.current.clear();
        if (event.code === 1008) {
          window.dispatchEvent(new CustomEvent(BLOCKED_EVENT));
          return;
        }
        if (disposed) return;
        const delay = chatReconnectDelayRef.current;
        chatReconnectDelayRef.current = Math.min(delay * 2, CHAT_RECONNECT_MAX_MS);
        chatReconnectTimerRef.current = window.setTimeout(connect, delay);
      };

      socket.onerror = () => {
        socket.close();
      };
    };

    connect();
    return () => {
      disposed = true;
      if (chatReconnectTimerRef.current != null) {
        window.clearTimeout(chatReconnectTimerRef.current);
        chatReconnectTimerRef.current = null;
      }
      if (chatPingTimerRef.current != null) {
        window.clearInterval(chatPingTimerRef.current);
        chatPingTimerRef.current = null;
      }
      const socket = chatSocketRef.current;
      chatSocketRef.current = null;
      if (socket) {
        socket.onclose = null;
        socket.onerror = null;
        socket.close();
      }
      chatSendResolversRef.current.forEach(resolve =>
        resolve({ ok: false, error: "连接已关闭", transportError: true }));
      chatSendResolversRef.current.clear();
    };
  }, [handleChatEnvelope, loadPrivateMessages, refreshPrivateConversations]);

  /**
   * 打开指定用户的点对点共享窗口。
   *
   * by AI.Coding
   */
  const openPrivateShare = useCallback((user: OnlineUser) => {
    if (user.current) return;
    setActivePrivatePeer(user);
    setPrivateMessages([]);
    setPrivateUploadTasks([]);
    setPrivateSendError(null);
    setPrivateSending(false);
    setPrivateToasts(prev => prev.filter(toast => toast.peerUserId !== user.id));
    void loadPrivateMessages(user.id, true);
  }, [loadPrivateMessages]);

  /**
   * 根据会话摘要打开对应用户窗口。
   *
   * by AI.Coding
   */
  const openPrivateShareByPeerId = useCallback((peerUserId: string) => {
    const onlineUser = usersRef.current.find(user => user.id === peerUserId);
    const conversation = privateConversationsRef.current.find(item => item.peerUserId === peerUserId);
    if (!onlineUser && !conversation) return;
    const peer = onlineUser ?? {
      id: peerUserId,
      ipAddress: conversation?.peerIpAddress ?? "",
      name: conversation?.peerDisplayName ?? peerUserId,
      initials: buildInitials(conversation?.peerDisplayName ?? peerUserId),
      joinedAt: new Date(),
      lastSeenAt: conversation?.lastSharedAt ?? new Date(),
      filesShared: 0,
      status: "offline" as const,
      hue: hashHue(conversation?.peerIpAddress ?? peerUserId),
      current: false,
    };
    openPrivateShare(peer);
  }, [openPrivateShare]);

  /**
   * 在当前聊天窗口上传文件。
   *
   * by AI.Coding
   */
  const handlePrivateUpload = useCallback((selectedFiles: globalThis.File[]) => {
    const peer = activePrivatePeerRef.current;
    if (!peer || selectedFiles.length === 0) return;
    const tasks = selectedFiles.map(file => ({
      id: Math.random().toString(36).slice(2),
      name: file.name,
      progress: 0,
      status: "uploading" as const,
    }));
    setPrivateUploadTasks(prev => [...prev, ...tasks]);
    selectedFiles.forEach((file, index) => {
      const task = tasks[index];
      uploadPrivateShareFile(peer.id, file, progress => {
        setPrivateUploadTasks(prev => prev.map(item => item.id === task.id ? { ...item, progress } : item));
      }).then(async (message) => {
        // WebSocket 可能已先推送同一条文件消息，HTTP 回包按 key 去重后再追加。
        const mapped = toPrivateShareMessage(message);
        setPrivateMessages(prev => prev.some(item => item.key === mapped.key) ? prev : [...prev, mapped]);
        setPrivateUploadTasks(prev => prev.filter(item => item.id !== task.id));
        await refreshPrivateConversations();
      }).catch(error => {
        setPrivateUploadTasks(prev => prev.map(item => item.id === task.id
          ? { ...item, progress: 100, status: "error", error: error instanceof Error ? error.message : "聊天文件上传失败" }
          : item));
      });
    });
  }, [refreshPrivateConversations]);

  /**
   * 在当前聊天窗口发送文本消息。
   *
   * by AI.Coding
   */
  const handlePrivateSendText = useCallback(async (content: string): Promise<boolean> => {
    const peer = activePrivatePeerRef.current;
    if (!peer) return false;
    setPrivateSending(true);
    setPrivateSendError(null);
    try {
      const result = await sendTextViaChatSocket(peer.id, content);
      if (result.ok) return true;
      if (!result.transportError) {
        setPrivateSendError(result.error ?? "消息发送失败");
        return false;
      }
      // 长连接不可用时回退 HTTP：消息仍落库，并实时推送给在线的接收方。
      const message = await sendPrivateTextMessage(peer.id, content);
      const mapped = toPrivateShareMessage(message);
      setPrivateMessages(prev => prev.some(item => item.key === mapped.key) ? prev : [...prev, mapped]);
      await refreshPrivateConversations();
      return true;
    } catch (error) {
      setPrivateSendError(error instanceof Error ? error.message : "消息发送失败");
      return false;
    } finally {
      setPrivateSending(false);
    }
  }, [refreshPrivateConversations, sendTextViaChatSocket]);

  /**
   * 将私有文件消息转换为可复用的预览模型。
   *
   * by AI.Coding
   */
  const toPreviewSharedFile = useCallback((message: PrivateFileMessage): SharedFile => ({
    id: message.fileId,
    name: message.name,
    size: message.size,
    type: message.type,
    uploader: message.senderDisplayName,
    uploadedAt: message.sentAt,
    downloads: message.downloads,
    accent: message.accent,
    bg: message.bg,
    downloadUrl: message.downloadUrl,
    previewUrl: message.previewUrl,
  }), []);

  const handleUpload = useCallback((selectedFiles: globalThis.File[]) => {
    const tasks: UploadTask[] = selectedFiles.map(file => ({
      id: Math.random().toString(36).slice(2),
      name: file.name,
      size: file.size,
      progress: 0,
      status: "uploading",
    }));
    setUploadTasks(prev => [...prev, ...tasks]);
    selectedFiles.forEach((file, index) => {
      const task = tasks[index];
      uploadFile(file, progress => {
        setUploadTasks(prev => prev.map(t => t.id === task.id ? { ...t, progress } : t));
      }).then(async () => {
        setUploadTasks(prev => prev.map(t => t.id === task.id ? { ...t, progress: 100, status: "done" } : t));
        await refreshFiles();
        setTimeout(() => setUploadTasks(prev => prev.filter(t => t.id !== task.id)), 2500);
      }).catch(error => {
        setUploadTasks(prev => prev.map(t => t.id === task.id
          ? { ...t, progress: Math.max(t.progress, 100), status: "error", error: error instanceof Error ? error.message : "上传失败" }
          : t));
      });
    });
  }, [refreshFiles]);

  const handleUploadFiles = useCallback((fl: FileList | null) => {
    if (!fl || fl.length === 0) return;
    handleUpload(Array.from(fl));
  }, [handleUpload]);

  const handleDownloadFile = useCallback((file: SharedFile) => {
    triggerUrlDownload(file.downloadUrl);
    // 下载次数由后端统计，触发下载后刷新列表以同步最新次数。
    setTimeout(() => refreshFiles(), 800);
  }, [refreshFiles]);

  /**
   * 判断公共文件是否由当前 IP 用户上传。
   *
   * by AI.Coding
   */
  const isOwnSharedFile = useCallback((file: SharedFile) => {
    return !!currentUser && file.uploaderIpAddress === currentUser.ipAddress;
  }, [currentUser]);

  /**
   * 删除当前用户上传的公共文件。
   *
   * by AI.Coding
   */
  const handleDeleteFile = useCallback(async (file: SharedFile) => {
    if (!window.confirm(`确定删除文件「${file.name}」？删除后所有人都无法再访问。`)) return;
    try {
      await deleteSharedFile(file.id);
      // 先本地移除，避免用户在下一次轮询前继续看到已删除文件。
      setFiles(prev => prev.filter(item => item.id !== file.id));
      setBatchFiles(prev => prev.filter(item => item.id !== file.id));
      setPreviewFile(prev => prev?.id === file.id ? null : prev);
      await refreshFiles();
    } catch (error) {
      alert(error instanceof Error ? error.message : "删除失败");
    }
  }, [refreshFiles]);

  /**
   * 下载聊天文件并刷新当前会话下载次数。
   *
   * by AI.Coding
   */
  const handlePrivateDownload = useCallback((message: PrivateShareMessage) => {
    if (message.kind !== "file") return;
    triggerUrlDownload(message.downloadUrl);
    const peer = activePrivatePeerRef.current;
    if (peer) {
      setTimeout(() => loadPrivateMessages(peer.id, false), 800);
    }
  }, [loadPrivateMessages]);

  /**
   * 删除当前用户在聊天会话中发送的文件。
   *
   * by AI.Coding
   */
  const handlePrivateDelete = useCallback(async (message: PrivateShareMessage) => {
    if (message.kind !== "file") return;
    if (!window.confirm(`确定删除文件「${message.name}」？删除后双方会话中都不再显示。`)) return;
    try {
      await deleteSharedFile(message.fileId);
      // 聊天删除成功后立即移除气泡，再用接口刷新保证会话状态一致。
      setPrivateMessages(prev => prev.filter(item => !(item.kind === "file" && item.fileId === message.fileId)));
      setPreviewFile(prev => prev?.id === message.fileId ? null : prev);
      const peer = activePrivatePeerRef.current;
      if (peer) {
        await loadPrivateMessages(peer.id, false);
      }
      await refreshPrivateConversations();
    } catch (error) {
      setPrivateMessageError(error instanceof Error ? error.message : "聊天文件删除失败");
    }
  }, [loadPrivateMessages, refreshPrivateConversations]);

  const handleBatchDownload = useCallback(async () => {
    if (batchFiles.length === 0) return;
    try {
      await downloadBatchFiles(batchFiles);
      setBatchFiles([]);
      await refreshFiles();
    } catch (error) {
      alert(error instanceof Error ? error.message : "批量下载失败");
    }
  }, [batchFiles, refreshFiles]);

  const toggleBatch = useCallback((f: SharedFile) => {
    setBatchFiles(prev => prev.find(p => p.id === f.id) ? prev.filter(p => p.id !== f.id) : [...prev, f]);
  }, []);

  const filterBar = (
    <div className="flex flex-col gap-3">
      <div className="relative">
        <Search size={14} className="absolute left-3.5 top-1/2 -translate-y-1/2 text-[#8890aa]"/>
        <input type="text" placeholder="搜索文件名或上传者..." value={search} onChange={e => setSearch(e.target.value)}
          className="w-full pl-9 pr-4 py-2.5 bg-[#f5f6fa] rounded-xl text-sm text-[#1a1d2e] placeholder-[#8890aa] border border-transparent focus:border-[#5b6af0] focus:bg-white focus:outline-none transition-all"/>
      </div>
      <div className="flex gap-1.5 overflow-x-auto [&::-webkit-scrollbar]:hidden">
        {(Object.keys(CATEGORY_META) as Category[]).map(cat => {
          const meta = CATEGORY_META[cat];
          const active = category === cat;
          const colors = TYPE_ACCENT[cat];
          return (
            <button key={cat} onClick={() => setCategory(cat)}
              className={`flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold whitespace-nowrap flex-shrink-0 transition-all ${active ? "text-white shadow-sm" : "bg-[#f5f6fa] text-[#8890aa] hover:text-[#1a1d2e] hover:bg-[#edf0f7]"}`}
              style={active ? { backgroundColor: colors.accent } : {}}>
              {meta.icon}{meta.label}
              <span className={`text-[10px] px-1.5 py-0.5 rounded-md font-mono ${active ? "bg-white/25 text-white" : "bg-white text-[#8890aa]"}`}>{counts[cat]}</span>
            </button>
          );
        })}
      </div>
    </div>
  );

  // ── Mobile ───────────────────────────────────────────────────────────────

  if (isMobile) {
    return (
      <div className="min-h-screen bg-[#f0f2f7] flex flex-col" style={{ fontFamily: "'Inter', sans-serif" }}>
        <input ref={mobileInputRef} type="file" multiple className="hidden" onChange={e => handleUploadFiles(e.target.files)}/>

        <div className="bg-white px-4 pt-12 pb-3 shadow-[0_1px_0_rgba(0,0,0,0.06)]">
          <div className="flex items-center justify-between mb-3">
            <div className="flex items-center gap-2">
              <div className="w-7 h-7 rounded-xl bg-[#5b6af0] flex items-center justify-center"><HardDrive size={13} className="text-white"/></div>
              <span className="text-base font-bold text-[#1a1d2e]">FileShare</span>
            </div>
            <button onClick={() => setShowUsers(true)}
              className="flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-[#f5f6fa] text-xs font-semibold text-[#8890aa] hover:bg-[#eef0fd] hover:text-[#5b6af0] transition-colors">
              <Users size={13}/>{activeUserCount} 在线
            </button>
          </div>
          {filterBar}
        </div>

        <div className="flex-1 overflow-y-auto bg-white mt-2 rounded-t-2xl shadow-[0_-2px_16px_rgba(0,0,0,0.04)]">
          <div className="px-4 py-3 border-b border-[#f4f5f8] flex items-center justify-between">
            <span className="text-xs text-[#8890aa]">{filtered.length} 个文件</span>
            <span className="text-xs text-[#8890aa]">{formatBytes(filtered.reduce((a, f) => a + f.size, 0))} 总计</span>
          </div>
          {filtered.length === 0 ? (
            <div className="flex flex-col items-center justify-center py-24 gap-3 text-[#8890aa]">
              <File size={36} className="opacity-20"/><p className="text-sm">{fileError ?? "没有找到匹配的文件"}</p>
            </div>
          ) : (
            filtered.map(f => (
              <MobileFileRow key={f.id} file={f}
                inBatch={!!batchFiles.find(b => b.id === f.id)}
                canDelete={isOwnSharedFile(f)}
                onToggleBatch={toggleBatch}
                onPreview={setPreviewFile}
                onDownload={handleDownloadFile}
                onDelete={handleDeleteFile}
              />
            ))
          )}
          <div className="h-32"/>
        </div>

        <MobileBatchBar files={batchFiles}
          onDownloadAll={handleBatchDownload}
          onClear={() => setBatchFiles([])}
        />

        {uploadTasks.length > 0 && (
          <div className="fixed top-4 left-4 right-4 z-50 flex flex-col gap-2">
            {uploadTasks.map(t => (
              <div key={t.id} className="bg-white rounded-2xl shadow-[0_8px_32px_rgba(0,0,0,0.12)] border border-[#f0f2f7] px-4 py-3">
                <div className="flex items-center justify-between mb-1.5">
                  <span className="text-xs font-semibold text-[#1a1d2e] truncate">{t.name}</span>
                  {t.status === "done" ? <CheckCircle2 size={13} className="text-emerald-500 flex-shrink-0"/> : t.status === "error" ? <X size={13} className="text-rose-500 flex-shrink-0"/> : <Clock size={13} className="text-[#5b6af0] flex-shrink-0 animate-spin"/>}
                </div>
                <div className="w-full bg-[#f0f2f7] rounded-full h-1.5">
                  <div className="h-1.5 rounded-full transition-all duration-300" style={{ width: `${t.progress}%`, backgroundColor: t.status === "done" ? "#10b981" : t.status === "error" ? "#ef4444" : "#5b6af0" }}/>
                </div>
                {t.error && <div className="mt-1 text-[10px] text-rose-500 truncate">{t.error}</div>}
              </div>
            ))}
          </div>
        )}

        <button onClick={() => mobileInputRef.current?.click()}
          className="fixed bottom-6 right-5 z-40 w-14 h-14 rounded-2xl bg-[#5b6af0] flex items-center justify-center shadow-[0_6px_24px_rgba(91,106,240,0.45)] hover:bg-[#4a58e0] active:scale-95 transition-all">
          <Upload size={22} className="text-white"/>
        </button>

        {showUsers && (
          <MobileUsersSheet
            users={usersWithPrivateUnread}
            userError={userError}
            onOpenPrivateShare={openPrivateShare}
            onClose={() => setShowUsers(false)}
            {...userEditControls}
          />
        )}
        <PrivateShareToastStack
          toasts={privateToasts}
          onOpen={openPrivateShareByPeerId}
          onDismiss={(toastId) => setPrivateToasts(prev => prev.filter(toast => toast.id !== toastId))}
        />
        {activePrivatePeer && (
          <PrivateShareWindow
            peer={{ ...activePrivatePeer, unreadPrivateCount: privateUnreadByPeer.get(activePrivatePeer.id) ?? 0 }}
            messages={privateMessages}
            uploadTasks={privateUploadTasks}
            loading={privateLoading}
            error={privateMessageError}
            sending={privateSending}
            sendError={privateSendError}
            onClose={() => setActivePrivatePeer(null)}
            onRetry={() => loadPrivateMessages(activePrivatePeer.id, true)}
            onUpload={handlePrivateUpload}
            onSendText={handlePrivateSendText}
            onDownload={handlePrivateDownload}
            onPreview={(message) => { if (message.kind === "file") setPreviewFile(toPreviewSharedFile(message)); }}
            onDelete={handlePrivateDelete}
          />
        )}
        {previewFile && <PreviewModal file={previewFile} onClose={() => setPreviewFile(null)} onDownload={handleDownloadFile}/>}
      </div>
    );
  }

  // ── Desktop ──────────────────────────────────────────────────────────────

  return (
    <div className="min-h-screen bg-[#f0f2f7] flex items-stretch gap-4 p-5" style={{ fontFamily: "'Inter', sans-serif" }}>
      <input ref={collapsedInputRef} type="file" multiple className="hidden" onChange={e => handleUploadFiles(e.target.files)}/>

      <div className="flex-1 min-w-0 bg-white rounded-3xl shadow-[0_4px_32px_rgba(0,0,0,0.08)] flex flex-col overflow-hidden relative">
        <div className="flex items-center justify-between px-6 py-4 border-b border-[#f0f2f7]">
          <div className="flex items-center gap-2.5">
            <div className="w-8 h-8 rounded-xl bg-[#5b6af0] flex items-center justify-center"><HardDrive size={15} className="text-white"/></div>
            <div>
              <div className="text-sm font-bold text-[#1a1d2e] leading-none">FileShare</div>
              <div className="text-[10px] text-[#8890aa] mt-0.5">无需登录，即可分享</div>
            </div>
          </div>
          <div className="flex items-center gap-1.5 text-xs text-[#8890aa]">
            <div className="w-1.5 h-1.5 rounded-full bg-emerald-400"/>
            {activeUserCount} 在线
          </div>
        </div>

        <div className="px-6 pt-4 pb-3 border-b border-[#f0f2f7]">{filterBar}</div>

        <div className="flex-1 overflow-y-auto p-6 [&::-webkit-scrollbar]:w-1.5 [&::-webkit-scrollbar-thumb]:bg-[#e0e4ef] [&::-webkit-scrollbar-thumb]:rounded-full">
          {filtered.length === 0 ? (
            <div className="flex flex-col items-center justify-center h-full gap-3 text-[#8890aa]">
              <File size={36} className="opacity-20"/><p className="text-sm">{fileError ?? "没有找到匹配的文件"}</p>
            </div>
          ) : (
            <div className="grid grid-cols-2 gap-3 lg:grid-cols-3 xl:grid-cols-4">
              {filtered.map(file => (
                <DesktopFileCard key={file.id} file={file}
                  canDelete={isOwnSharedFile(file)}
                  onDragStart={(f) => { draggedFileRef.current = f; setIsFileDragging(true); }}
                  onDragEnd={() => { draggedFileRef.current = null; setIsFileDragging(false); }}
                  onPreview={setPreviewFile}
                  onDownload={handleDownloadFile}
                  onDelete={handleDeleteFile}
                />
              ))}
            </div>
          )}
        </div>

        <div className="px-6 py-3 border-t border-[#f0f2f7] flex items-center justify-between">
          <span className="text-xs text-[#8890aa]">{filtered.length} 个文件</span>
          <span className="text-xs text-[#8890aa]">{formatBytes(filtered.reduce((a, f) => a + f.size, 0))} 总计</span>
        </div>

        <FloatingBatchZone
          batchFiles={batchFiles} isFileDragging={isFileDragging} draggedFileRef={draggedFileRef}
          onAdd={(f) => setBatchFiles(prev => prev.find(p => p.id === f.id) ? prev : [...prev, f])}
          onDownloadAll={handleBatchDownload}
          onClear={() => setBatchFiles([])}
        />
      </div>

      {collapsed
        ? <RightPanelCollapsed users={usersWithPrivateUnread} onExpand={() => setCollapsed(false)} onUploadClick={() => collapsedInputRef.current?.click()}/>
        : (
          <RightPanelExpanded
            users={usersWithPrivateUnread}
            userError={userError}
            uploadTasks={uploadTasks}
            onUpload={handleUpload}
            onCollapse={() => setCollapsed(true)}
            onOpenPrivateShare={openPrivateShare}
            {...userEditControls}
          />
        )
      }

      <PrivateShareToastStack
        toasts={privateToasts}
        onOpen={openPrivateShareByPeerId}
        onDismiss={(toastId) => setPrivateToasts(prev => prev.filter(toast => toast.id !== toastId))}
      />
      {activePrivatePeer && (
        <PrivateShareWindow
          peer={{ ...activePrivatePeer, unreadPrivateCount: privateUnreadByPeer.get(activePrivatePeer.id) ?? 0 }}
          messages={privateMessages}
          uploadTasks={privateUploadTasks}
          loading={privateLoading}
          error={privateMessageError}
          sending={privateSending}
          sendError={privateSendError}
          onClose={() => setActivePrivatePeer(null)}
          onRetry={() => loadPrivateMessages(activePrivatePeer.id, true)}
          onUpload={handlePrivateUpload}
          onSendText={handlePrivateSendText}
          onDownload={handlePrivateDownload}
          onPreview={(message) => { if (message.kind === "file") setPreviewFile(toPreviewSharedFile(message)); }}
          onDelete={handlePrivateDelete}
        />
      )}
      {previewFile && <PreviewModal file={previewFile} onClose={() => setPreviewFile(null)} onDownload={handleDownloadFile}/>}
    </div>
  );
}
