import {
  Fragment,
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from "react";
import {
  Archive,
  Check,
  Download,
  Eye,
  File as FileBase,
  FileText,
  Film,
  Image as ImageIcon,
  Pencil,
  Plus,
  Search,
  Send,
  Trash2,
  X,
} from "lucide-react";
import {
  deleteSharedFile,
  fetchPrivateConversationMessages,
  fetchPrivateConversations,
  markPrivateConversationRead,
  sendPrivateTextMessage,
  triggerUrlDownload,
  updateCurrentUserRemark,
  uploadPrivateShareFile,
} from "../lib/api";
import { ChatSocket } from "../lib/chatSocket";
import {
  buildInitials,
  formatBytes,
  formatDate,
  formatTime,
  hashHue,
  toPrivateConversation,
  toPrivateShareMessage,
  TYPE_ACCENT,
} from "../lib/format";
import type {
  ChatSendResult,
  ChatSocketEnvelope,
  OnlineUser,
  PrivateConversation,
  PrivateFileMessage,
  PrivateShareMessage,
  SharedFile,
} from "../lib/types";

interface MessagesProps {
  controls: ReactNode;
  users: OnlineUser[];
  currentUser: OnlineUser | null;
  onOpenQuickLook: (file: SharedFile) => void;
  onRefreshUsers: () => Promise<void>;
  onUnreadChange: (count: number) => void;
  onNotify: (title: string, body?: string) => void;
}

interface UploadState {
  name: string;
  progress: number;
}

function conversationTime(value: Date | null): string {
  if (!value) return "";
  const now = new Date();
  const sameDay = value.toDateString() === now.toDateString();
  if (sameDay) return formatTime(value);
  const yesterday = new Date(now);
  yesterday.setDate(now.getDate() - 1);
  if (value.toDateString() === yesterday.toDateString()) return "昨天";
  if (now.getTime() - value.getTime() < 7 * 86400_000) {
    return ["周日", "周一", "周二", "周三", "周四", "周五", "周六"][value.getDay()];
  }
  return formatDate(value);
}

function dayLabel(value: Date): string {
  const now = new Date();
  if (value.toDateString() === now.toDateString()) return "今天";
  const yesterday = new Date(now);
  yesterday.setDate(now.getDate() - 1);
  if (value.toDateString() === yesterday.toDateString()) return "昨天";
  return formatDate(value);
}

export default function Messages({
  controls,
  users,
  currentUser,
  onOpenQuickLook,
  onRefreshUsers,
  onUnreadChange,
  onNotify,
}: MessagesProps) {
  const [conversations, setConversations] = useState<PrivateConversation[]>([]);
  const [activePeerId, setActivePeerId] = useState<string | null>(null);
  const [messages, setMessages] = useState<PrivateShareMessage[]>([]);
  const [search, setSearch] = useState("");
  const [loadingMessages, setLoadingMessages] = useState(false);
  const [messageError, setMessageError] = useState<string | null>(null);
  const [sendError, setSendError] = useState<string | null>(null);
  const [sending, setSending] = useState(false);
  const [draft, setDraft] = useState("");
  const [uploadState, setUploadState] = useState<UploadState | null>(null);
  const [connected, setConnected] = useState(false);
  const [identityEditing, setIdentityEditing] = useState(false);
  const [identityDraft, setIdentityDraft] = useState("");
  const [identityError, setIdentityError] = useState<string | null>(null);

  const socketRef = useRef<ChatSocket | null>(null);
  const activePeerRef = useRef<string | null>(null);
  const usersRef = useRef(users);
  const currentUserRef = useRef(currentUser);
  const notifyRef = useRef(onNotify);
  const loadMessagesRef = useRef<((peerId: string, silent?: boolean) => Promise<void>) | null>(null);
  const handleEnvelopeRef = useRef<(envelope: ChatSocketEnvelope) => void>(() => undefined);
  const messagesRef = useRef<HTMLDivElement | null>(null);
  const fileInputRef = useRef<HTMLInputElement | null>(null);

  activePeerRef.current = activePeerId;
  usersRef.current = users;
  currentUserRef.current = currentUser;
  notifyRef.current = onNotify;

  const refreshConversations = useCallback(async () => {
    try {
      const list = (await fetchPrivateConversations()).map(toPrivateConversation);
      setConversations(list);
      setActivePeerId((prev) => {
        if (prev) return prev;
        return list[0]?.peerUserId ?? null;
      });
    } catch {
      // 会话摘要轮询失败时保留上一次结果。
    }
  }, []);

  const loadMessages = useCallback(async (peerId: string, silent = false) => {
    if (!silent) setLoadingMessages(true);
    try {
      const list = (await fetchPrivateConversationMessages(peerId)).map(toPrivateShareMessage);
      if (activePeerRef.current !== peerId) return;
      setMessages(list);
      setMessageError(null);
      const result = await markPrivateConversationRead(peerId);
      if (activePeerRef.current !== peerId) return;
      socketRef.current?.sendRead(peerId);
      setConversations((prev) =>
        prev.map((conversation) =>
          conversation.peerUserId === peerId
            ? { ...conversation, unreadCount: result.unreadCount }
            : conversation,
        ),
      );
    } catch (error) {
      if (activePeerRef.current === peerId) {
        setMessageError(error instanceof Error ? error.message : "会话加载失败");
      }
    } finally {
      if (!silent) setLoadingMessages(false);
    }
  }, []);
  loadMessagesRef.current = loadMessages;

  useEffect(() => {
    void refreshConversations();
    const timer = window.setInterval(() => void refreshConversations(), 5_000);
    return () => window.clearInterval(timer);
  }, [refreshConversations]);

  useEffect(() => {
    if (activePeerId) void loadMessages(activePeerId);
  }, [activePeerId, loadMessages]);

  const handleEnvelope = useCallback(
    (envelope: ChatSocketEnvelope) => {
      if (envelope.type === "message" && envelope.message) {
        const message = toPrivateShareMessage(envelope.message);
        const peerId = message.mine ? message.receiverUserId : message.senderUserId;
        if (peerId === activePeerRef.current) {
          setMessages((prev) =>
            prev.some((item) => item.key === message.key) ? prev : [...prev, message],
          );
          if (!message.mine) {
            socketRef.current?.sendRead(peerId);
            const result = markPrivateConversationRead(peerId).catch(() => null);
            void result;
            setConversations((prev) =>
              prev.map((conversation) =>
                conversation.peerUserId === peerId
                  ? { ...conversation, unreadCount: 0 }
                  : conversation,
              ),
            );
          }
        } else if (!message.mine) {
          void refreshConversations();
          const preview =
            message.kind === "text"
              ? message.content.slice(0, 40)
              : `发来文件：${message.name}`;
          notifyRef.current("新消息", `${message.senderDisplayName}：${preview}`);
        }
        return;
      }

      if (envelope.type === "sent" && envelope.message) {
        const message = toPrivateShareMessage(envelope.message);
        if (message.receiverUserId === activePeerRef.current) {
          setMessages((prev) =>
            prev.some((item) => item.key === message.key) ? prev : [...prev, message],
          );
        }
        void refreshConversations();
        return;
      }

      if (envelope.type === "read") {
        const readerUserId = envelope.readerUserId == null ? null : String(envelope.readerUserId);
        const peerUserId = envelope.peerUserId == null ? null : String(envelope.peerUserId);
        if (readerUserId && currentUserRef.current?.id === readerUserId && peerUserId) {
          setConversations((prev) =>
            prev.map((conversation) =>
              conversation.peerUserId === peerUserId
                ? { ...conversation, unreadCount: 0 }
                : conversation,
            ),
          );
        }
        if (readerUserId && readerUserId === activePeerRef.current) {
          setMessages((prev) =>
            prev.map((item) =>
              item.mine && item.receiverUserId === readerUserId ? { ...item, read: true } : item,
            ),
          );
        }
        return;
      }

      if (envelope.type === "error") {
        setSendError(envelope.error ?? "消息发送失败");
      }
    },
    [refreshConversations],
  );
  handleEnvelopeRef.current = handleEnvelope;

  useEffect(() => {
    const socket = new ChatSocket({
      onEnvelope: (envelope) => handleEnvelopeRef.current(envelope),
      onStatus: (isConnected) => {
        setConnected(isConnected);
        if (isConnected) {
          void refreshConversations();
          const peer = activePeerRef.current;
          if (peer) void loadMessagesRef.current?.(peer, true);
        }
      },
    });
    socketRef.current = socket;
    return () => {
      socket.close();
      socketRef.current = null;
    };
  }, [refreshConversations]);

  useEffect(() => {
    onUnreadChange(conversations.reduce((sum, conversation) => sum + conversation.unreadCount, 0));
  }, [conversations, onUnreadChange]);

  useEffect(() => {
    if (!identityEditing) setIdentityDraft(currentUser?.name ?? "");
  }, [currentUser, identityEditing]);

  useEffect(() => {
    const container = messagesRef.current;
    if (container) container.scrollTop = container.scrollHeight;
  }, [messages.length, activePeerId, uploadState?.progress]);

  const activeConversation = conversations.find(
    (conversation) => conversation.peerUserId === activePeerId,
  );
  const activeUser = users.find((user) => user.id === activePeerId);
  const activePeer =
    activePeerId && (activeConversation || activeUser)
      ? {
          id: activePeerId,
          name: activeConversation?.peerDisplayName ?? activeUser?.name ?? "会话",
          ipAddress: activeConversation?.peerIpAddress ?? activeUser?.ipAddress ?? "",
          online: activeUser?.status === "active",
          hue: activeUser?.hue ?? hashHue(activeConversation?.peerIpAddress ?? activePeerId),
        }
      : null;

  const keyword = search.trim().toLowerCase();
  const filteredConversations = conversations.filter((conversation) => {
    if (!keyword) return true;
    return (
      conversation.peerDisplayName.toLowerCase().includes(keyword) ||
      (conversation.lastMessagePreview ?? "").toLowerCase().includes(keyword) ||
      (conversation.lastFileName ?? "").toLowerCase().includes(keyword)
    );
  });
  const otherUsers = useMemo(
    () =>
      users
        .filter((user) => !user.current)
        .filter((user) => {
          if (!keyword) return true;
          return user.name.toLowerCase().includes(keyword) || user.ipAddress.includes(keyword);
        })
        .sort((a, b) => {
          if (a.status !== b.status) return a.status === "active" ? -1 : 1;
          return a.name.localeCompare(b.name);
        }),
    [keyword, users],
  );

  const startChat = (user: OnlineUser) => {
    setSendError(null);
    setActivePeerId(user.id);
  };

  const sendText = async () => {
    if (!activePeer || sending) return;
    const content = draft.trim();
    if (!content) return;
    if (content.length > 2000) {
      setSendError("消息不能超过 2000 个字符");
      return;
    }
    setSending(true);
    setSendError(null);
    let result: ChatSendResult = { ok: false, transportError: true };
    if (socketRef.current) {
      result = await socketRef.current.sendText(activePeer.id, content);
    }
    if (!result.ok && result.transportError) {
      try {
        const message = await sendPrivateTextMessage(activePeer.id, content);
        if (activePeerRef.current === activePeer.id) {
          const converted = toPrivateShareMessage(message);
          setMessages((prev) => [...prev, converted]);
        }
        result = { ok: true };
      } catch (error) {
        result = {
          ok: false,
          error: error instanceof Error ? error.message : "消息发送失败",
        };
      }
    }
    if (result.ok) {
      setDraft("");
      void refreshConversations();
    } else {
      setSendError(result.error ?? "消息发送失败");
    }
    setSending(false);
  };

  const uploadFile = async (file: File) => {
    if (!activePeer || uploadState) return;
    setSendError(null);
    setUploadState({ name: file.name, progress: 0 });
    try {
      const message = await uploadPrivateShareFile(activePeer.id, file, (progress) => {
        setUploadState({ name: file.name, progress });
      });
      if (activePeerRef.current === activePeer.id) {
        const converted = toPrivateShareMessage(message);
        setMessages((prev) => [...prev, converted]);
      }
      void refreshConversations();
    } catch (error) {
      setSendError(error instanceof Error ? error.message : "文件发送失败");
    } finally {
      setUploadState(null);
    }
  };

  const deleteMessageFile = async (message: PrivateFileMessage) => {
    if (!window.confirm(`确定删除文件「${message.name}」？删除后双方会话中都不再显示。`)) return;
    try {
      await deleteSharedFile(message.fileId);
      setMessages((prev) =>
        prev.filter((item) => !(item.kind === "file" && item.fileId === message.fileId)),
      );
      void refreshConversations();
    } catch (error) {
      setSendError(error instanceof Error ? error.message : "删除失败");
    }
  };

  const toPreviewFile = (message: PrivateFileMessage): SharedFile => {
    const colors = TYPE_ACCENT[message.type] ?? TYPE_ACCENT.others;
    return {
      id: message.fileId,
      name: message.name,
      size: message.size,
      type: message.type,
      uploader: message.senderDisplayName,
      uploadedAt: message.sentAt,
      downloads: message.downloads,
      accent: colors.accent,
      bg: colors.bg,
      downloadUrl: message.downloadUrl,
      previewUrl: message.previewUrl,
      uploaderIpAddress: "",
      transient: true,
    };
  };

  const saveIdentity = async () => {
    const value = identityDraft.trim();
    if (value.length > 30) {
      setIdentityError("备注名不能超过 30 个字符");
      return;
    }
    try {
      await updateCurrentUserRemark(value);
      await onRefreshUsers();
      setIdentityEditing(false);
      setIdentityError(null);
    } catch (error) {
      setIdentityError(error instanceof Error ? error.message : "备注保存失败");
    }
  };

  let lastDay = "";
  const renderedMessages = messages.map((message) => {
    const label = dayLabel(message.sentAt);
    const showDay = label !== lastDay;
    lastDay = label;
    const mine = message.mine;
    let body: ReactNode;
    if (message.kind === "text") {
      body = <div className="bubble">{message.content}</div>;
    } else if (message.type === "images" && message.previewUrl) {
      body = (
        <button className="msg-image-btn" onClick={() => onOpenQuickLook(toPreviewFile(message))}>
          <img className="msg-image" src={message.previewUrl} alt={message.name} />
        </button>
      );
    } else {
      const colors = TYPE_ACCENT[message.type] ?? TYPE_ACCENT.others;
      const Icon =
        message.type === "images"
          ? ImageIcon
          : message.type === "documents"
            ? FileText
            : message.type === "videos"
              ? Film
              : message.type === "archives"
                ? Archive
                : FileBase;
      body = (
        <div className="file-bubble">
          <span className="fb-ico" style={{ background: `linear-gradient(135deg,${colors.accent},${colors.bg})` }}>
            <Icon className="ic" size={15} />
          </span>
          <span className="fb-main">
            <span className="fb-name">{message.name}</span>
            <span className="fb-size">{formatBytes(message.size)}</span>
          </span>
          <span className="fb-actions">
            {message.previewUrl && (
              <button className="fb-action" title="预览" onClick={() => onOpenQuickLook(toPreviewFile(message))}>
                <Eye className="ic" size={13} />
              </button>
            )}
            <button
              className="fb-action"
              title="下载"
              onClick={() => triggerUrlDownload(message.downloadUrl)}
            >
              <Download className="ic" size={13} />
            </button>
            {mine && (
              <button className="fb-action" title="删除" onClick={() => void deleteMessageFile(message)}>
                <Trash2 className="ic" size={13} />
              </button>
            )}
          </span>
        </div>
      );
    }
    return (
      <Fragment key={message.key}>
        {showDay && <div className="chat-date">{label}</div>}
        <div className={`msg ${mine ? "me" : "them"}`}>
          {body}
          <div className="msg-time">{formatTime(message.sentAt)}</div>
        </div>
      </Fragment>
    );
  });

  return (
    <>
      <div className="window-toolbar window-drag" data-drag-handle>
        {controls}
        <div className="window-title">私享消息</div>
        <div className="toolbar-spacer" />
        <span className={`chat-status ${connected ? "online" : ""}`}>
          <i />
          {connected ? "实时连接" : "正在重连"}
        </span>
      </div>

      <div className="messages-body">
        <aside className="messages-sidebar">
          <label className="search-field side-search">
            <Search className="ic" size={14} />
            <input
              value={search}
              onChange={(event) => setSearch(event.target.value)}
              placeholder="搜索会话或用户"
            />
          </label>

          <div className="sidebar-section">会话</div>
          <div className="conv-list">
            {filteredConversations.map((conversation) => {
              const hue = hashHue(conversation.peerIpAddress);
              return (
                <button
                  key={conversation.peerUserId}
                  className={`conv-item ${conversation.peerUserId === activePeerId ? "active" : ""}`}
                  onClick={() => setActivePeerId(conversation.peerUserId)}
                >
                  <span
                    className="conv-avatar"
                    style={{ background: `hsl(${hue} 55% 52%)` }}
                  >
                    {buildInitials(conversation.peerDisplayName)}
                  </span>
                  <span className="conv-main">
                    <span className="conv-name">{conversation.peerDisplayName}</span>
                    <span className="conv-preview">
                      {conversation.lastMessagePreview ??
                        conversation.lastFileName ??
                        "暂无消息"}
                    </span>
                  </span>
                  <span className="conv-side">
                    <span className="conv-time">{conversationTime(conversation.lastSharedAt)}</span>
                    {conversation.unreadCount > 0 && (
                      <span className="conv-badge">{conversation.unreadCount}</span>
                    )}
                  </span>
                </button>
              );
            })}
            {!filteredConversations.length && (
              <div className="messages-empty">暂无会话，从下方在线用户开始聊天</div>
            )}
          </div>

          <div className="sidebar-section">其他用户 · {otherUsers.length}</div>
          <div className="online-users">
            {otherUsers.map((user) => (
              <button
                key={user.id}
                className={`conv-item ${user.id === activePeerId ? "active" : ""}`}
                onClick={() => startChat(user)}
              >
                <span className="conv-avatar" style={{ background: `hsl(${user.hue} 55% 52%)` }}>
                  {user.initials}
                </span>
                <span className="conv-main">
                  <span className="conv-name">
                    {user.name}
                    {user.status === "active" && <i className="online-dot" />}
                  </span>
                  <span className="conv-preview">{user.ipAddress}</span>
                </span>
              </button>
            ))}
            {!otherUsers.length && <div className="messages-empty">当前没有其他用户</div>}
          </div>

          {currentUser && (
            <div className="identity-row">
              {identityEditing ? (
                <>
                  <input
                    className="identity-input"
                    value={identityDraft}
                    maxLength={30}
                    autoFocus
                    onChange={(event) => setIdentityDraft(event.target.value)}
                    onKeyDown={(event) => {
                      if (event.key === "Enter") void saveIdentity();
                      if (event.key === "Escape") setIdentityEditing(false);
                    }}
                  />
                  <button className="identity-action" onClick={() => void saveIdentity()} title="保存">
                    <Check className="ic" size={13} />
                  </button>
                  <button className="identity-action" onClick={() => setIdentityEditing(false)} title="取消">
                    <X className="ic" size={13} />
                  </button>
                </>
              ) : (
                <>
                  <span className="conv-avatar" style={{ background: `hsl(${currentUser.hue} 55% 52%)` }}>
                    {currentUser.initials}
                  </span>
                  <span className="identity-name">{currentUser.name}</span>
                  <button
                    className="identity-action"
                    title="修改我的备注"
                    onClick={() => setIdentityEditing(true)}
                  >
                    <Pencil className="ic" size={13} />
                  </button>
                </>
              )}
            </div>
          )}
          {identityError && <div className="identity-error">{identityError}</div>}
        </aside>

        <main className="chat">
          {activePeer ? (
            <>
              <div className="chat-header">
                <span
                  className="conv-avatar"
                  style={{ background: `hsl(${activePeer.hue} 55% 52%)` }}
                >
                  {buildInitials(activePeer.name)}
                </span>
                <div className="chat-head-main">
                  <div className="chat-head-name">{activePeer.name}</div>
                  <div className="chat-head-sub">
                    {activePeer.online && <span className="online-dot" />}
                    {activePeer.online ? "在线" : "离线"} · {activePeer.ipAddress}
                  </div>
                </div>
              </div>

              <div
                className="chat-messages"
                ref={messagesRef}
                onDragOver={(event) => event.preventDefault()}
                onDrop={(event) => {
                  event.preventDefault();
                  const file = event.dataTransfer.files?.[0];
                  if (file) void uploadFile(file);
                }}
              >
                {loadingMessages && !messages.length ? (
                  <div className="messages-empty">正在加载会话…</div>
                ) : messageError ? (
                  <div className="messages-empty">
                    {messageError}
                    <button className="btn-link" onClick={() => void loadMessages(activePeer.id)}>
                      重试
                    </button>
                  </div>
                ) : !messages.length && !uploadState ? (
                  <div className="messages-empty">还没有消息，发一句问候吧</div>
                ) : (
                  renderedMessages
                )}
                {uploadState && (
                  <div className="msg me">
                    <div className="bubble upload-bubble">
                      正在上传 {uploadState.name} · {uploadState.progress}%
                      <span className="upload-bar">
                        <i style={{ width: `${uploadState.progress}%` }} />
                      </span>
                    </div>
                  </div>
                )}
              </div>

              {sendError && (
                <div className="chat-send-error">
                  {sendError}
                  <button className="btn-link" onClick={() => setSendError(null)}>
                    关闭
                  </button>
                </div>
              )}

              <footer className="chat-input-bar">
                <button
                  className="round-btn"
                  title="发送文件"
                  onClick={() => fileInputRef.current?.click()}
                  disabled={!!uploadState}
                >
                  <Plus className="ic" size={16} />
                </button>
                <input
                  ref={fileInputRef}
                  type="file"
                  hidden
                  onChange={(event) => {
                    const file = event.target.files?.[0];
                    if (file) void uploadFile(file);
                    event.target.value = "";
                  }}
                />
                <textarea
                  className="chat-input"
                  rows={1}
                  value={draft}
                  maxLength={2000}
                  placeholder="输入消息"
                  onChange={(event) => setDraft(event.target.value)}
                  onKeyDown={(event) => {
                    if (event.key === "Enter" && !event.shiftKey) {
                      event.preventDefault();
                      void sendText();
                    }
                  }}
                />
                <button
                  className="send-btn"
                  title="发送"
                  disabled={sending || !draft.trim()}
                  onClick={() => void sendText()}
                >
                  <Send className="ic" size={15} />
                </button>
              </footer>
            </>
          ) : (
            <div className="messages-empty messages-empty-chat">
              <div className="empty-icon">
                <Send className="ic" size={30} />
              </div>
              <b>选择一个会话开始聊天</b>
              <span>从左侧会话或在线用户中选择</span>
            </div>
          )}
        </main>
      </div>
    </>
  );
}
