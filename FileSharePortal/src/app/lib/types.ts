export type Category = "all" | "images" | "documents" | "videos" | "archives" | "others";

export interface SharedFile {
  id: string;
  name: string;
  size: number;
  type: Category;
  uploader: string;
  uploadedAt: Date;
  downloads: number;
  accent: string;
  bg: string;
  downloadUrl: string;
  uploaderIpAddress?: string;
  previewUrl?: string | null;
  scope?: "public" | "private";
  recipientName?: string | null;
  expiresAt?: Date | null;
  adminFile?: boolean;
  transient?: boolean;
}

export interface OnlineUser {
  id: string;
  ipAddress: string;
  name: string;
  remarkName?: string | null;
  initials: string;
  joinedAt: Date;
  lastSeenAt: Date;
  lastHeartbeatAt?: Date | null;
  filesShared: number;
  status: "active" | "offline";
  hue: number;
  current: boolean;
  unreadPrivateCount?: number;
}

export interface UploadTask {
  id: string;
  name: string;
  size: number;
  progress: number;
  status: "uploading" | "done" | "error";
  error?: string;
}

export interface PrivateUploadTask {
  id: string;
  name: string;
  progress: number;
  status: "uploading" | "error";
  error?: string;
}

export type PrivateMessageKind = "file" | "text";

export interface PrivateConversation {
  peerUserId: string;
  peerDisplayName: string;
  peerIpAddress: string;
  lastSharedAt: Date | null;
  lastFileName: string | null;
  lastMessageType: PrivateMessageKind | null;
  lastMessagePreview: string | null;
  unreadCount: number;
}

export interface PrivateMessageBase {
  key: string;
  id: string;
  senderUserId: string;
  senderDisplayName: string;
  receiverUserId: string;
  receiverDisplayName: string;
  sentAt: Date;
  mine: boolean;
  read: boolean;
}

export interface PrivateFileMessage extends PrivateMessageBase {
  kind: "file";
  fileId: string;
  name: string;
  size: number;
  type: Category;
  downloads: number;
  downloadUrl: string;
  previewUrl?: string | null;
  accent: string;
  bg: string;
}

export interface PrivateTextMessage extends PrivateMessageBase {
  kind: "text";
  content: string;
}

export type PrivateShareMessage = PrivateFileMessage | PrivateTextMessage;

export interface PrivateToast {
  id: string;
  peerUserId: string;
  peerDisplayName: string;
  count: number;
  preview: string | null;
}

export interface ApiUser {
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

export interface ApiSharedFile {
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

export interface ApiPrivateConversation {
  peerUserId: number;
  peerDisplayName: string;
  peerIpAddress: string;
  lastSharedAt: string | null;
  lastFileName: string | null;
  lastMessageType: PrivateMessageKind | null;
  lastMessagePreview: string | null;
  unreadCount: number;
}

export interface ApiPrivateConversationMessage {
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

export interface ApiPrivateReadResult {
  peerUserId: number;
  unreadCount: number;
}

export type ChatSocketEventType = "connected" | "message" | "sent" | "read" | "error" | "pong";

export interface ChatSocketEnvelope {
  type: ChatSocketEventType;
  message?: ApiPrivateConversationMessage;
  clientMessageId?: string;
  readerUserId?: number;
  peerUserId?: number;
  unreadCount?: number;
  error?: string;
}

export interface ChatSendResult {
  ok: boolean;
  error?: string;
  transportError?: boolean;
}
