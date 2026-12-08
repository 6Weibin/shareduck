import type {
  ApiPrivateConversation,
  ApiPrivateConversationMessage,
  ApiSharedFile,
  ApiUser,
  Category,
  OnlineUser,
  PrivateConversation,
  PrivateFileMessage,
  PrivateShareMessage,
  PrivateTextMessage,
  SharedFile,
} from "./types";

export const TYPE_ACCENT: Record<Category, { accent: string; bg: string }> = {
  all: { accent: "#5b6af0", bg: "#eef0fd" },
  images: { accent: "#a855f7", bg: "#f5eeff" },
  documents: { accent: "#5b6af0", bg: "#eef0fd" },
  videos: { accent: "#ec4899", bg: "#fef0f7" },
  archives: { accent: "#f59e0b", bg: "#fff8ed" },
  others: { accent: "#10b981", bg: "#edfaf5" },
};

export const CATEGORY_LABEL: Record<Category, string> = {
  all: "全部",
  images: "图片",
  documents: "文档",
  videos: "视频",
  archives: "压缩包",
  others: "其他",
};

export const CATEGORY_ORDER: Category[] = [
  "images",
  "documents",
  "videos",
  "archives",
  "others",
];

export const PREVIEWABLE_DOCUMENT_EXTENSIONS = new Set([
  "pdf", "md", "markdown", "txt", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
]);

export const HTML_PREVIEW_EXTENSIONS = new Set([
  "md", "markdown", "txt", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
]);

export const HEARTBEAT_INTERVAL_MS = 30_000;
export const LIST_REFRESH_INTERVAL_MS = 5_000;
export const REMARK_MAX_LENGTH = 30;
export const CHAT_SOCKET_PATH = "/ws/private-chat";
export const CHAT_RECONNECT_MIN_MS = 1_000;
export const CHAT_RECONNECT_MAX_MS = 5_000;
export const CHAT_PING_INTERVAL_MS = 25_000;
export const CHAT_SEND_TIMEOUT_MS = 10_000;

export function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1048576) return `${(bytes / 1024).toFixed(1)} KB`;
  if (bytes < 1073741824) return `${(bytes / 1048576).toFixed(1)} MB`;
  return `${(bytes / 1073741824).toFixed(2)} GB`;
}

export function formatRel(date: Date): string {
  const seconds = Math.floor((Date.now() - date.getTime()) / 1000);
  if (seconds < 60) return `${seconds}秒前`;
  if (seconds < 3600) return `${Math.floor(seconds / 60)}分钟前`;
  if (seconds < 86400) return `${Math.floor(seconds / 3600)}小时前`;
  return `${Math.floor(seconds / 86400)}天前`;
}

export function formatDate(date: Date): string {
  const month = `${date.getMonth() + 1}`.padStart(2, "0");
  const day = `${date.getDate()}`.padStart(2, "0");
  return `${month}月${day}日`;
}

export function formatTime(date: Date): string {
  return `${`${date.getHours()}`.padStart(2, "0")}:${`${date.getMinutes()}`.padStart(2, "0")}`;
}

export function guessCategory(name: string): Category {
  const extension = name.split(".").pop()?.toLowerCase() ?? "";
  if (["png", "jpg", "jpeg", "gif", "webp", "svg"].includes(extension)) return "images";
  if (["pdf", "doc", "docx", "txt", "md", "xls", "xlsx", "ppt", "pptx"].includes(extension)) return "documents";
  if (["mp4", "mov", "avi", "mkv", "webm"].includes(extension)) return "videos";
  if (["zip", "tar", "gz", "rar", "7z", "bz2"].includes(extension)) return "archives";
  return "others";
}

export function getFileExtension(name: string): string {
  return name.split(".").pop()?.toLowerCase() ?? "";
}

export function canPreviewFile(file: SharedFile): boolean {
  if (!file.previewUrl) return false;
  if (file.type === "images" || file.type === "videos") return true;
  return PREVIEWABLE_DOCUMENT_EXTENSIONS.has(getFileExtension(file.name));
}

export function parseApiDate(value: string | null | undefined): Date | null {
  if (!value) return null;
  return new Date(value);
}

export function buildInitials(displayName: string): string {
  const chars = Array.from(displayName.replace(/[.\-_:：\s]/g, "")).slice(0, 2);
  return chars.length > 0 ? chars.join("").toUpperCase() : "IP";
}

export function hashHue(seed: string): number {
  let hash = 0;
  Array.from(seed).forEach((char) => {
    hash = (hash * 31 + char.charCodeAt(0)) % 360;
  });
  return hash;
}

export function toOnlineUser(apiUser: ApiUser): OnlineUser {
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

export function toSharedFile(apiFile: ApiSharedFile): SharedFile {
  const colors = TYPE_ACCENT[apiFile.type] ?? TYPE_ACCENT.others;
  return {
    id: String(apiFile.id),
    name: apiFile.name,
    size: apiFile.size,
    type: apiFile.type,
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

export function toPrivateConversation(apiConversation: ApiPrivateConversation): PrivateConversation {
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

export function toPrivateShareMessage(apiMessage: ApiPrivateConversationMessage): PrivateShareMessage {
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
