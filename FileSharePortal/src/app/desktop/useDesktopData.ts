import { useCallback, useEffect, useRef, useState } from "react";
import {
  deleteSharedFile,
  downloadBatchFiles,
  fetchCurrentUser,
  fetchFiles,
  fetchOnlineUsers,
  sendHeartbeat,
  uploadFile,
} from "../lib/api";
import { toOnlineUser, toSharedFile } from "../lib/format";
import type { OnlineUser, SharedFile, UploadTask } from "../lib/types";

interface NotifyOptions {
  title: string;
  body?: string;
  app?: "finder" | "messages" | "activity" | "settings";
}

interface UseDesktopDataOptions {
  notify: (options: NotifyOptions) => void;
}

const FILES_REFRESH_MS = 5_000;
const USERS_REFRESH_MS = 5_000;
const HEARTBEAT_MS = 30_000;

export function useDesktopData({ notify }: UseDesktopDataOptions) {
  const [files, setFiles] = useState<SharedFile[]>([]);
  const [users, setUsers] = useState<OnlineUser[]>([]);
  const [currentUser, setCurrentUser] = useState<OnlineUser | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [uploadTasks, setUploadTasks] = useState<UploadTask[]>([]);

  const filesBusy = useRef(false);
  const usersBusy = useRef(false);
  const mounted = useRef(true);

  const notifyRef = useRef(notify);
  notifyRef.current = notify;

  const refreshFiles = useCallback(async () => {
    if (filesBusy.current) return;
    filesBusy.current = true;
    try {
      const apiFiles = await fetchFiles();
      if (!mounted.current) return;
      setFiles(apiFiles.map(toSharedFile));
      setError(null);
    } catch (err) {
      if (!mounted.current) return;
      setError(err instanceof Error ? err.message : "文件列表加载失败");
    } finally {
      filesBusy.current = false;
      if (mounted.current) setLoading(false);
    }
  }, []);

  const refreshUsers = useCallback(async () => {
    if (usersBusy.current) return;
    usersBusy.current = true;
    try {
      const apiUsers = await fetchOnlineUsers();
      if (!mounted.current) return;
      const nextUsers = apiUsers.map(toOnlineUser);
      setUsers(nextUsers);
      setCurrentUser(nextUsers.find((user) => user.current) ?? null);
    } catch {
      // 用户列表失败时保留上一次结果，避免顶部在线数闪烁。
    } finally {
      usersBusy.current = false;
    }
  }, []);

  useEffect(() => {
    mounted.current = true;
    void refreshFiles();
    void sendHeartbeat()
      .then(() => refreshUsers())
      .catch(() => void refreshUsers());

    const filesTimer = window.setInterval(() => void refreshFiles(), FILES_REFRESH_MS);
    const usersTimer = window.setInterval(() => void refreshUsers(), USERS_REFRESH_MS);
    const heartbeatTimer = window.setInterval(async () => {
      try {
        await sendHeartbeat();
      } catch {
        // 心跳失败交给下一轮轮询恢复。
      }
    }, HEARTBEAT_MS);

    return () => {
      mounted.current = false;
      window.clearInterval(filesTimer);
      window.clearInterval(usersTimer);
      window.clearInterval(heartbeatTimer);
    };
  }, [refreshFiles, refreshUsers]);

  const upload = useCallback(async (fileList: File[]) => {
    const accepted = fileList.filter((file) => file.size > 0);
    if (!accepted.length) return;

    const tasks: UploadTask[] = accepted.map((file) => ({
      id: `${Date.now()}-${Math.random().toString(36).slice(2)}`,
      name: file.name,
      size: file.size,
      progress: 0,
      status: "uploading",
    }));
    setUploadTasks((prev) => [...tasks, ...prev]);

    await Promise.all(
      accepted.map(async (file, index) => {
        const task = tasks[index];
        try {
          await uploadFile(file, (progress) => {
            if (!mounted.current) return;
            setUploadTasks((prev) =>
              prev.map((item) => (item.id === task.id ? { ...item, progress } : item)),
            );
          });
          if (!mounted.current) return;
          setUploadTasks((prev) =>
            prev.map((item) =>
              item.id === task.id ? { ...item, progress: 100, status: "done" } : item,
            ),
          );
          notifyRef.current({ title: "上传完成", body: file.name, app: "finder" });
        } catch (err) {
          if (!mounted.current) return;
          setUploadTasks((prev) =>
            prev.map((item) =>
              item.id === task.id
                ? { ...item, status: "error", error: err instanceof Error ? err.message : "上传失败" }
                : item,
            ),
          );
          notifyRef.current({
            title: "上传失败",
            body: `${file.name}：${err instanceof Error ? err.message : "未知错误"}`,
            app: "finder",
          });
        }
      }),
    );

    if (!mounted.current) return;
    await refreshFiles();
    window.setTimeout(() => {
      if (!mounted.current) return;
      setUploadTasks((prev) => prev.filter((task) => !tasks.some((done) => done.id === task.id)));
    }, 2_500);
  }, [refreshFiles]);

  const removeFile = useCallback(async (file: SharedFile) => {
    await deleteSharedFile(file.id);
    if (!mounted.current) return;
    setFiles((prev) => prev.filter((item) => item.id !== file.id));
    notifyRef.current({ title: "已删除", body: file.name, app: "finder" });
    await refreshFiles();
  }, [refreshFiles]);

  const batchDownload = useCallback(async (selected: SharedFile[]) => {
    if (!selected.length) return;
    await downloadBatchFiles(selected);
  }, []);

  const isOwnFile = useCallback((file: SharedFile) => {
    return !!currentUser && file.uploaderIpAddress === currentUser.ipAddress;
  }, [currentUser]);

  return {
    files,
    users,
    currentUser,
    loading,
    error,
    uploadTasks,
    refreshFiles,
    refreshUsers,
    upload,
    removeFile,
    batchDownload,
    isOwnFile,
  };
}
