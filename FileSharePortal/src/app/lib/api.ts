import type {
  ApiPrivateConversation,
  ApiPrivateConversationMessage,
  ApiPrivateReadResult,
  ApiSharedFile,
  ApiUser,
  SharedFile,
} from "./types";

export class ApiError extends Error {
  status: number;
  code?: string;

  constructor(message: string, status: number, code?: string) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = code;
  }
}

export const BLOCKED_EVENT = "fileshare:blocked";

function markBlocked() {
  if (typeof window !== "undefined") {
    window.dispatchEvent(new CustomEvent(BLOCKED_EVENT));
  }
}

/**
 * IP 用户接口调用工具。错误响应优先使用后端 message，并保留 code 供黑名单等场景判断。
 */
export async function requestJson<T>(path: string, init?: RequestInit): Promise<T> {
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
      message = body.message ?? body.error ?? message;
      code = body.code;
    } catch {
      // 非 JSON 错误响应保持通用提示。
    }
    if (response.status === 403 && code === "IP_BLACKLISTED") {
      markBlocked();
    }
    throw new ApiError(message, response.status, code);
  }
  if (response.status === 204) {
    return undefined as T;
  }
  return response.json() as Promise<T>;
}

export function fetchCurrentUser(): Promise<ApiUser> {
  return requestJson<ApiUser>("/api/users/current");
}

export function fetchOnlineUsers(): Promise<ApiUser[]> {
  return requestJson<ApiUser[]>("/api/users/online");
}

export function sendHeartbeat(): Promise<ApiUser> {
  return requestJson<ApiUser>("/api/users/current/heartbeat", { method: "POST" });
}

export function updateCurrentUserRemark(remarkName: string): Promise<ApiUser> {
  return requestJson<ApiUser>("/api/users/current/remark", {
    method: "PUT",
    body: JSON.stringify({ remarkName }),
  });
}

export function fetchFiles(): Promise<ApiSharedFile[]> {
  return requestJson<ApiSharedFile[]>("/api/files");
}

export async function deleteSharedFile(fileId: string): Promise<void> {
  const response = await fetch(`/api/files/${fileId}`, { method: "DELETE" });
  if (response.ok) return;
  let message = `删除失败：${response.status}`;
  try {
    const body = await response.json() as { message?: string; error?: string };
    message = body.message ?? body.error ?? message;
  } catch {
    // 删除接口异常响应不一定是 JSON。
  }
  throw new ApiError(message, response.status);
}

export function uploadFile(
  file: globalThis.File,
  onProgress: (progress: number) => void,
): Promise<ApiSharedFile> {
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
      reject(new ApiError(resolveUploadError(xhr), xhr.status));
    };
    xhr.onerror = () => reject(new Error("上传失败，请检查网络或服务状态"));
    xhr.send(formData);
  });
}

export function resolveUploadError(xhr: XMLHttpRequest): string {
  try {
    const body = JSON.parse(xhr.responseText) as { message?: string; error?: string };
    return body.message ?? body.error ?? `上传失败：${xhr.status}`;
  } catch {
    return `上传失败：${xhr.status}`;
  }
}

export function triggerBlobDownload(blob: Blob, fileName: string): void {
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = fileName;
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}

export function triggerUrlDownload(url: string): void {
  const link = document.createElement("a");
  link.href = url;
  document.body.appendChild(link);
  link.click();
  link.remove();
}

export async function downloadBatchFiles(files: SharedFile[]): Promise<void> {
  const response = await fetch("/api/files/batch-download", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ fileIds: files.map((file) => Number(file.id)) }),
  });
  if (!response.ok) {
    throw new Error(`批量下载失败：${response.status}`);
  }
  const blob = await response.blob();
  triggerBlobDownload(blob, `fileshare-${new Date().toISOString().replace(/[:.]/g, "-")}.zip`);
}

export function fetchPrivateConversations(): Promise<ApiPrivateConversation[]> {
  return requestJson<ApiPrivateConversation[]>("/api/private-shares/conversations");
}

export function fetchPrivateConversationMessages(peerUserId: string): Promise<ApiPrivateConversationMessage[]> {
  return requestJson<ApiPrivateConversationMessage[]>(`/api/private-shares/conversations/${peerUserId}/messages`);
}

export function sendPrivateTextMessage(peerUserId: string, content: string): Promise<ApiPrivateConversationMessage> {
  return requestJson<ApiPrivateConversationMessage>(`/api/private-shares/conversations/${peerUserId}/messages`, {
    method: "POST",
    body: JSON.stringify({ content }),
  });
}

export function uploadPrivateShareFile(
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
      reject(new ApiError(resolveUploadError(xhr), xhr.status));
    };
    xhr.onerror = () => reject(new Error("文件上传失败，请检查网络或服务状态"));
    xhr.send(formData);
  });
}

export function markPrivateConversationRead(peerUserId: string): Promise<ApiPrivateReadResult> {
  return requestJson<ApiPrivateReadResult>(`/api/private-shares/conversations/${peerUserId}/read`, { method: "POST" });
}
