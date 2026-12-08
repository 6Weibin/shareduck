import { BLOCKED_EVENT } from "./api";
import {
  CHAT_PING_INTERVAL_MS,
  CHAT_RECONNECT_MAX_MS,
  CHAT_RECONNECT_MIN_MS,
  CHAT_SEND_TIMEOUT_MS,
  CHAT_SOCKET_PATH,
} from "./format";
import type { ChatSendResult, ChatSocketEnvelope } from "./types";

interface ChatSocketHandlers {
  onEnvelope: (envelope: ChatSocketEnvelope) => void;
  onStatus: (connected: boolean) => void;
}

export class ChatSocket {
  private socket: WebSocket | null = null;
  private closedByUser = false;
  private reconnectDelay = CHAT_RECONNECT_MIN_MS;
  private reconnectTimer = 0;
  private pingTimer = 0;
  private pending = new Map<string, (result: ChatSendResult) => void>();
  private handlers: ChatSocketHandlers;

  constructor(handlers: ChatSocketHandlers) {
    this.handlers = handlers;
    this.connect();
  }

  private connect(): void {
    if (this.closedByUser) return;
    const protocol = window.location.protocol === "https:" ? "wss:" : "ws:";
    const socket = new WebSocket(`${protocol}//${window.location.host}${CHAT_SOCKET_PATH}`);
    this.socket = socket;

    socket.onopen = () => {
      if (this.closedByUser) {
        socket.close();
        return;
      }
      this.reconnectDelay = CHAT_RECONNECT_MIN_MS;
      this.handlers.onStatus(true);
      if (this.pingTimer) window.clearInterval(this.pingTimer);
      this.pingTimer = window.setInterval(() => {
        if (socket.readyState === WebSocket.OPEN) {
          socket.send(JSON.stringify({ type: "ping" }));
        }
      }, CHAT_PING_INTERVAL_MS);
    };

    socket.onmessage = (event) => {
      let envelope: ChatSocketEnvelope;
      try {
        envelope = JSON.parse(event.data as string) as ChatSocketEnvelope;
      } catch {
        return;
      }
      if ((envelope.type === "sent" || envelope.type === "error") && envelope.clientMessageId) {
        const resolve = this.pending.get(envelope.clientMessageId);
        if (resolve) {
          this.pending.delete(envelope.clientMessageId);
          resolve(
            envelope.type === "sent"
              ? { ok: true }
              : { ok: false, error: envelope.error ?? "消息发送失败" },
          );
        }
      }
      this.handlers.onEnvelope(envelope);
    };

    socket.onclose = (event) => {
      if (this.pingTimer) {
        window.clearInterval(this.pingTimer);
        this.pingTimer = 0;
      }
      this.socket = null;
      this.handlers.onStatus(false);
      this.pending.forEach((resolve) =>
        resolve({ ok: false, error: "连接已断开", transportError: true }),
      );
      this.pending.clear();
      if (this.closedByUser) return;
      if (event.code === 1008) {
        window.dispatchEvent(new CustomEvent(BLOCKED_EVENT));
        return;
      }
      const delay = this.reconnectDelay;
      this.reconnectDelay = Math.min(this.reconnectDelay * 2, CHAT_RECONNECT_MAX_MS);
      this.reconnectTimer = window.setTimeout(() => this.connect(), delay);
    };

    socket.onerror = () => {
      socket.close();
    };
  }

  sendText(peerUserId: string, content: string): Promise<ChatSendResult> {
    if (!this.socket || this.socket.readyState !== WebSocket.OPEN) {
      return Promise.resolve({ ok: false, error: "实时连接未就绪", transportError: true });
    }
    const clientMessageId = `${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
    return new Promise((resolve) => {
      this.pending.set(clientMessageId, resolve);
      this.socket?.send(
        JSON.stringify({
          type: "send",
          peerUserId: Number(peerUserId),
          content,
          clientMessageId,
        }),
      );
      window.setTimeout(() => {
        const pending = this.pending.get(clientMessageId);
        if (!pending) return;
        this.pending.delete(clientMessageId);
        pending({ ok: false, error: "消息发送超时", transportError: true });
      }, CHAT_SEND_TIMEOUT_MS);
    });
  }

  sendRead(peerUserId: string): void {
    if (!this.socket || this.socket.readyState !== WebSocket.OPEN) return;
    this.socket.send(JSON.stringify({ type: "read", peerUserId: Number(peerUserId) }));
  }

  close(): void {
    this.closedByUser = true;
    if (this.reconnectTimer) {
      window.clearTimeout(this.reconnectTimer);
      this.reconnectTimer = 0;
    }
    if (this.pingTimer) {
      window.clearInterval(this.pingTimer);
      this.pingTimer = 0;
    }
    const socket = this.socket;
    this.socket = null;
    if (socket) {
      socket.onclose = null;
      socket.onerror = null;
      socket.close();
    }
    this.pending.forEach((resolve) =>
      resolve({ ok: false, error: "连接已关闭", transportError: true }),
    );
    this.pending.clear();
  }
}
