import { useEffect, useMemo, useRef, useState, type DragEvent, type ReactNode } from "react";
import {
  Archive,
  Clock,
  Download,
  Eye,
  File as FileIconBase,
  FileText,
  Film,
  Folder,
  Grid2X2,
  Image as ImageIcon,
  List,
  Lock,
  Play,
  Search,
  Trash2,
  Upload,
  User,
  X,
  type LucideIcon,
} from "lucide-react";
import { downloadAdminUrl, fetchAdminBlob } from "../lib/adminApi";
import { triggerUrlDownload } from "../lib/api";
import { CATEGORY_LABEL, formatBytes, formatRel, TYPE_ACCENT } from "../lib/format";
import type { Category, OnlineUser, SharedFile, UploadTask } from "../lib/types";

export type FinderCategory = "all" | "mine" | "recent" | Exclude<Category, "all">;

interface FinderProps {
  controls: ReactNode;
  files: SharedFile[];
  currentUser: OnlineUser | null;
  onlineCount: number;
  loading: boolean;
  error: string | null;
  uploadTasks: UploadTask[];
  isOwnFile: (file: SharedFile) => boolean;
  adminMode?: boolean;
  query: string;
  category: FinderCategory;
  sheetOpen: boolean;
  onQueryChange: (value: string) => void;
  onCategoryChange: (value: FinderCategory) => void;
  onOpenSheet: () => void;
  onCloseSheet: () => void;
  onUpload: (files: File[]) => Promise<void>;
  onRemoveFile: (file: SharedFile) => Promise<void>;
  onBatchDownload: (files: SharedFile[]) => Promise<void>;
  onQuickLook: (file: SharedFile) => void;
  onNotify: (title: string, body?: string) => void;
}

const CATEGORY_GRADIENT: Record<Exclude<Category, "all">, [string, string]> = {
  images: ["#5ee7a0", "#0fb56f"],
  documents: ["#7b8cff", "#4a58e0"],
  videos: ["#b58cff", "#7c3aed"],
  archives: ["#ffc46b", "#f08c00"],
  others: ["#a1a1aa", "#6e6e73"],
};

const CATEGORY_ICON = {
  images: ImageIcon,
  documents: FileText,
  videos: Film,
  archives: Archive,
  others: FileIconBase,
};

const TITLES: Record<FinderCategory, string> = {
  all: "全部文件",
  mine: "我的上传",
  recent: "最近使用",
  images: "图片",
  documents: "文档",
  videos: "视频",
  archives: "压缩包",
  others: "其他",
};

interface ContextMenuState {
  x: number;
  y: number;
  file: SharedFile;
}

/**
 * 管理端图片预览需要 token，先用 Blob 拉取再转成 object URL。
 */
function AdminThumb({
  url,
  fallback,
  className = "file-thumb-img",
}: {
  url: string;
  fallback: ReactNode;
  className?: string;
}) {
  const [src, setSrc] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    let objectUrl: string | null = null;
    setSrc(null);
    fetchAdminBlob(url)
      .then((blob) => {
        if (cancelled) return;
        objectUrl = URL.createObjectURL(blob);
        setSrc(objectUrl);
      })
      .catch(() => {
        if (!cancelled) setSrc(null);
      });
    return () => {
      cancelled = true;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [url]);

  return src ? <img className={className} src={src} alt="" loading="lazy" /> : <>{fallback}</>;
}

export default function Finder({
  controls,
  files,
  currentUser,
  onlineCount,
  loading,
  error,
  uploadTasks,
  isOwnFile,
  adminMode = false,
  query,
  category,
  sheetOpen,
  onQueryChange,
  onCategoryChange,
  onOpenSheet,
  onCloseSheet,
  onUpload,
  onRemoveFile,
  onBatchDownload,
  onQuickLook,
  onNotify,
}: FinderProps) {
  const [view, setView] = useState<"grid" | "list">("grid");
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [contextMenu, setContextMenu] = useState<ContextMenuState | null>(null);
  const [dragging, setDragging] = useState(false);
  const [sheetDragging, setSheetDragging] = useState(false);
  const sheetInputRef = useRef<HTMLInputElement | null>(null);

  useEffect(() => {
    setSelected((prev) => {
      const next = new Set(Array.from(prev).filter((id) => files.some((file) => file.id === id)));
      return next.size === prev.size ? prev : next;
    });
  }, [files]);

  useEffect(() => {
    if (!contextMenu) return;
    const close = () => setContextMenu(null);
    window.addEventListener("click", close);
    window.addEventListener("scroll", close, true);
    return () => {
      window.removeEventListener("click", close);
      window.removeEventListener("scroll", close, true);
    };
  }, [contextMenu]);

  const counts = useMemo(() => {
    const mine = currentUser
      ? files.filter((file) => file.uploaderIpAddress === currentUser.ipAddress).length
      : 0;
    const byCategory: Record<string, number> = { all: files.length, mine };
    files.forEach((file) => {
      byCategory[file.type] = (byCategory[file.type] ?? 0) + 1;
    });
    return byCategory;
  }, [files, currentUser]);

  const visibleFiles = useMemo(() => {
    let list = files;
    if (category === "mine") {
      list = currentUser
        ? list.filter((file) => file.uploaderIpAddress === currentUser.ipAddress)
        : [];
    } else if (category === "recent") {
      list = [...list].sort((a, b) => b.uploadedAt.getTime() - a.uploadedAt.getTime()).slice(0, 8);
    } else if (category !== "all") {
      list = list.filter((file) => file.type === category);
    }
    const keyword = query.trim().toLowerCase();
    if (keyword) {
      list = list.filter(
        (file) =>
          file.name.toLowerCase().includes(keyword) ||
          file.uploader.toLowerCase().includes(keyword),
      );
    }
    return list;
  }, [category, currentUser, files, query]);

  const totalSize = useMemo(
    () => visibleFiles.reduce((sum, file) => sum + file.size, 0),
    [visibleFiles],
  );

  const selectedFiles = useMemo(
    () => files.filter((file) => selected.has(file.id)),
    [files, selected],
  );

  const toggleSelect = (file: SharedFile, additive: boolean) => {
    setSelected((prev) => {
      if (!additive) return new Set([file.id]);
      const next = new Set(prev);
      if (next.has(file.id)) next.delete(file.id);
      else next.add(file.id);
      return next;
    });
  };

  const handleDownload = (file: SharedFile) => {
    if (file.adminFile) {
      void downloadAdminUrl(file.downloadUrl, file.name).catch((err) =>
        onNotify("下载失败", err instanceof Error ? err.message : "未知错误"),
      );
      return;
    }
    triggerUrlDownload(file.downloadUrl);
  };

  const handleDelete = async (file: SharedFile) => {
    if (!window.confirm(`确定删除文件「${file.name}」？删除后所有人都无法再访问。`)) return;
    try {
      await onRemoveFile(file);
      setSelected((prev) => {
        const next = new Set(prev);
        next.delete(file.id);
        return next;
      });
    } catch (err) {
      onNotify("删除失败", err instanceof Error ? err.message : "未知错误");
    }
  };

  const handleDownloadSelected = async () => {
    if (!selectedFiles.length) return;
    if (selectedFiles.length === 1) {
      handleDownload(selectedFiles[0]);
      return;
    }
    try {
      await onBatchDownload(selectedFiles);
    } catch (err) {
      onNotify("批量下载失败", err instanceof Error ? err.message : "未知错误");
    }
  };

  const handleFiles = (fileList: FileList | File[]) => {
    const filesArray = Array.from(fileList);
    if (!filesArray.length) return;
    void onUpload(filesArray);
  };

  const onDrop = (event: DragEvent<HTMLDivElement>, inSheet: boolean) => {
    event.preventDefault();
    if (inSheet) setSheetDragging(false);
    else setDragging(false);
    if (event.dataTransfer.files?.length) handleFiles(event.dataTransfer.files);
  };

  const uploadingCount = uploadTasks.filter((task) => task.status === "uploading").length;

  const renderThumb = (file: SharedFile) => {
    const Icon = file.type === "all" ? FileIconBase : CATEGORY_ICON[file.type as Exclude<Category, "all">];
    const gradient = CATEGORY_GRADIENT[(file.type === "all" ? "others" : file.type) as Exclude<Category, "all">];
    const imagePreview = file.type === "images" && !!file.previewUrl;
    return (
      <div
        className="file-thumb"
        title={imagePreview ? "点击查看原图" : undefined}
        onClick={
          imagePreview
            ? (event) => {
                event.stopPropagation();
                onQuickLook(file);
              }
            : undefined
        }
        style={
          imagePreview
            ? { background: `${gradient[0]}`, cursor: "pointer" }
            : { background: `linear-gradient(135deg,${gradient[0]},${gradient[1]})` }
        }
      >
        {imagePreview ? (
          file.adminFile ? (
            <AdminThumb url={file.previewUrl ?? ""} fallback={<Icon className="ic" />} />
          ) : (
            <img className="file-thumb-img" src={file.previewUrl ?? ""} alt="" loading="lazy" />
          )
        ) : (
          <Icon className="ic" />
        )}
        {file.type === "videos" && (
          <span className="thumb-play">
            <Play className="ic" />
          </span>
        )}
        {file.scope === "private" && (
          <span className="file-lock" title="私享文件">
            <Lock className="ic" />
          </span>
        )}
      </div>
    );
  };

  const categories: Array<{ key: FinderCategory; label: string; icon: LucideIcon; count?: number; section: string }> = [
    { key: "all", label: "全部文件", icon: Folder, count: counts.all, section: "收藏夹" },
    { key: "mine", label: "我的上传", icon: User, count: counts.mine, section: "收藏夹" },
    { key: "recent", label: "最近使用", icon: Clock, section: "收藏夹" },
    { key: "images", label: "图片", icon: ImageIcon, count: counts.images, section: "分类" },
    { key: "documents", label: "文档", icon: FileText, count: counts.documents, section: "分类" },
    { key: "videos", label: "视频", icon: Film, count: counts.videos, section: "分类" },
    { key: "archives", label: "压缩包", icon: Archive, count: counts.archives, section: "分类" },
    { key: "others", label: "其他", icon: FileIconBase, count: counts.others, section: "分类" },
  ];

  return (
    <>
      <div className="window-toolbar finder-toolbar window-drag" data-drag-handle>
        {controls}
        <div className="finder-title-block">
          <div className="finder-title">{TITLES[category]}</div>
          <div className="finder-sub">ShareDuck · 共享空间</div>
        </div>
        {adminMode && <span className="admin-badge">管理员视图</span>}
        <div className="toolbar-spacer" />
        <div className="segmented" id="view-toggle">
          <button
            className={view === "grid" ? "active" : ""}
            title="图标视图"
            onClick={() => setView("grid")}
          >
            <Grid2X2 className="ic" size={15} />
          </button>
          <button
            className={view === "list" ? "active" : ""}
            title="列表视图"
            onClick={() => setView("list")}
          >
            <List className="ic" size={15} />
          </button>
        </div>
        <label className="search-field">
          <Search className="ic" size={14} />
          <input
            value={query}
            onChange={(event) => onQueryChange(event.target.value)}
            placeholder="搜索文件"
            autoComplete="off"
          />
        </label>
        <button
          className="icon-btn"
          title="下载所选"
          onClick={() => void handleDownloadSelected()}
          disabled={!selectedFiles.length}
        >
          <Download className="ic" size={16} />
        </button>
        <button className="btn-accent" onClick={onOpenSheet}>
          <Upload className="ic" size={14} />
          上传
        </button>
      </div>

      <div
        className="finder-body"
        onDragOver={(event) => {
          event.preventDefault();
          setDragging(true);
        }}
        onDragLeave={() => setDragging(false)}
        onDrop={(event) => onDrop(event, false)}
      >
        <aside className="sidebar finder-sidebar">
          {["收藏夹", "分类"].map((section) => (
            <div key={section}>
              <div className="sidebar-section">{section}</div>
              {categories
                .filter((item) => item.section === section)
                .map((item) => {
                  const Icon = item.icon;
                  return (
                    <button
                      key={item.key}
                      className={`sidebar-item ${category === item.key ? "active" : ""}`}
                      onClick={() => onCategoryChange(item.key)}
                    >
                      <Icon className="ic" size={16} />
                      <span>{item.label}</span>
                      {item.count != null && <span className="side-count">{item.count}</span>}
                    </button>
                  );
                })}
            </div>
          ))}
        </aside>

        <main className="finder-content">
          <div className="finder-pathbar">
            <div className="finder-path">
              <span>共享空间</span>
              <span className="path-sep">/</span>
              <b>{TITLES[category]}</b>
            </div>
            <span className="finder-count-text">{visibleFiles.length} 个项目</span>
          </div>

          <div className="finder-scroll">
            {loading && !files.length ? (
              <div className="finder-empty">
                <Clock className="ic" size={42} />
                <h4>正在加载共享空间</h4>
                <p>请稍候…</p>
              </div>
            ) : error ? (
              <div className="finder-empty">
                <X className="ic" size={42} />
                <h4>文件列表加载失败</h4>
                <p>{error}</p>
              </div>
            ) : visibleFiles.length === 0 ? (
              <div className="finder-empty">
                <Search className="ic" size={42} />
                <h4>没有找到文件</h4>
                <p>试试其他关键词，或切换到“全部文件”</p>
              </div>
            ) : view === "grid" ? (
              <div className="file-grid">
                {visibleFiles.map((file) => (
                  <div
                    key={file.id}
                    className={`file-card ${selected.has(file.id) ? "selected" : ""}`}
                    onClick={(event) => toggleSelect(file, event.metaKey || event.ctrlKey)}
                    onDoubleClick={() => onQuickLook(file)}
                    onContextMenu={(event) => {
                      event.preventDefault();
                      setSelected(new Set([file.id]));
                      setContextMenu({ x: event.clientX, y: event.clientY, file });
                    }}
                  >
                    {renderThumb(file)}
                    <div className="file-name">{file.name}</div>
                    <div className="file-sub">
                      {file.scope === "private"
                        ? `${formatBytes(file.size)} · 私享给 ${file.recipientName ?? "对方"}`
                        : `${formatBytes(file.size)} · ${file.uploader}`}
                    </div>
                  </div>
                ))}
              </div>
            ) : (
              <div className="file-list-wrap">
                <table className="file-list">
                  <thead>
                    <tr>
                      <th>名称</th>
                      <th>大小</th>
                      <th>类型</th>
                      <th>上传者</th>
                      <th>修改日期</th>
                      {adminMode && <th>范围</th>}
                    </tr>
                  </thead>
                  <tbody>
                    {visibleFiles.map((file) => {
                      const Icon = CATEGORY_ICON[(file.type === "all" ? "others" : file.type) as Exclude<Category, "all">];
                      const gradient = CATEGORY_GRADIENT[(file.type === "all" ? "others" : file.type) as Exclude<Category, "all">];
                      const imagePreview = file.type === "images" && !!file.previewUrl;
                      return (
                        <tr
                          key={file.id}
                          className={selected.has(file.id) ? "selected" : ""}
                          onClick={(event) => toggleSelect(file, event.metaKey || event.ctrlKey)}
                          onDoubleClick={() => onQuickLook(file)}
                          onContextMenu={(event) => {
                            event.preventDefault();
                            setSelected(new Set([file.id]));
                            setContextMenu({ x: event.clientX, y: event.clientY, file });
                          }}
                        >
                          <td>
                            <div className="name-cell">
                              <span
                                className="mini-icon"
                                style={{
                                  padding: imagePreview ? 0 : undefined,
                                  background: imagePreview
                                    ? gradient[0]
                                    : `linear-gradient(135deg,${gradient[0]},${gradient[1]})`,
                                }}
                              >
                                {imagePreview ? (
                                  file.adminFile ? (
                                    <AdminThumb
                                      url={file.previewUrl ?? ""}
                                      className="mini-thumb-img"
                                      fallback={<Icon className="ic" />}
                                    />
                                  ) : (
                                    <img
                                      className="mini-thumb-img"
                                      src={file.previewUrl ?? ""}
                                      alt=""
                                      loading="lazy"
                                    />
                                  )
                                ) : (
                                  <Icon className="ic" />
                                )}
                              </span>
                              <span>{file.name}</span>
                            </div>
                          </td>
                          <td>{formatBytes(file.size)}</td>
                          <td>{CATEGORY_LABEL[file.type]}</td>
                          <td>{file.uploader}</td>
                          <td>{formatRel(file.uploadedAt)}</td>
                          {adminMode && (
                            <td>{file.scope === "private" ? "私享" : "公开"}</td>
                          )}
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            )}

            {dragging && (
              <div className="finder-drop-hint">
                <Upload className="ic" size={28} />
                <b>释放以上传到共享空间</b>
              </div>
            )}
          </div>

          {selectedFiles.length > 0 && (
            <div className="finder-batch">
              <span>
                已选 {selectedFiles.length} 个 · {formatBytes(selectedFiles.reduce((sum, file) => sum + file.size, 0))}
              </span>
              <div className="toolbar-spacer" />
              <button className="btn-ghost" onClick={() => setSelected(new Set())}>
                取消
              </button>
              <button className="btn-accent" onClick={() => void handleDownloadSelected()}>
                <Download className="ic" size={13} />
                批量下载
              </button>
            </div>
          )}

          <footer className="finder-status">
            <span>
              {visibleFiles.length} 个项目，{formatBytes(totalSize)}
            </span>
            <span>在线 {onlineCount} 人</span>
          </footer>
        </main>
      </div>

      {sheetOpen && (
        <div
          className="sheet-backdrop"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget) onCloseSheet();
          }}
        >
          <div className="sheet">
            <div className="sheet-head">
              <div>
                <h3>上传文件</h3>
                <p>
                  {adminMode
                    ? "文件进入公开共享区，上传者显示为“超级管理员”。"
                    : `文件进入公开共享区，上传者显示为“${currentUser?.name ?? "当前用户"}”。`}
                </p>
              </div>
              <button className="icon-btn" onClick={onCloseSheet} aria-label="关闭">
                <X className="ic" size={16} />
              </button>
            </div>

            <div
              className={`dropzone ${sheetDragging ? "drag" : ""}`}
              onClick={() => sheetInputRef.current?.click()}
              onDragOver={(event) => {
                event.preventDefault();
                setSheetDragging(true);
              }}
              onDragLeave={() => setSheetDragging(false)}
              onDrop={(event) => onDrop(event, true)}
            >
              <div className="dz-icon">
                <Upload className="ic" size={24} />
              </div>
              <b>拖拽文件到这里，或点击选择</b>
              <small>支持多文件同时上传，上传进度实时显示</small>
              <input
                ref={sheetInputRef}
                type="file"
                multiple
                hidden
                onChange={(event) => {
                  if (event.target.files) handleFiles(event.target.files);
                  event.target.value = "";
                }}
              />
            </div>

            {uploadTasks.length > 0 && (
              <div className="upload-list">
                {uploadTasks.map((task) => {
                  const Icon = task.status === "error" ? FileIconBase : FileText;
                  return (
                    <div className="upload-item" key={task.id}>
                      <span
                        className="u-ico"
                        style={{ background: task.status === "error" ? "#ef4444" : "#5b6af0" }}
                      >
                        <Icon className="ic" size={13} />
                      </span>
                      <div className="u-main">
                        <div className="u-name">{task.name}</div>
                        {task.status === "error" ? (
                          <div className="u-error">{task.error ?? "上传失败"}</div>
                        ) : (
                          <div className="progress">
                            <i style={{ width: `${task.progress}%` }} />
                          </div>
                        )}
                      </div>
                      <span className={`u-state ${task.status === "done" ? "done" : task.status === "error" ? "err" : ""}`}>
                        {task.status === "done" ? "完成" : task.status === "error" ? "失败" : `${task.progress}%`}
                      </span>
                    </div>
                  );
                })}
              </div>
            )}

            <div className="sheet-actions">
              <div className="toolbar-spacer" />
              <button className="btn-ghost" onClick={onCloseSheet}>
                {uploadingCount > 0 ? "后台继续" : "完成"}
              </button>
            </div>
          </div>
        </div>
      )}

      {contextMenu && (
        <div
          className="context-menu"
          style={{
            left: Math.min(contextMenu.x, window.innerWidth - 210),
            top: Math.min(contextMenu.y, window.innerHeight - 150),
          }}
          onClick={(event) => event.stopPropagation()}
        >
          <button
            className="context-item"
            onClick={() => {
              onQuickLook(contextMenu.file);
              setContextMenu(null);
            }}
          >
            <span className="ci-left">
              <Eye className="ic" size={13} /> 快速预览
            </span>
          </button>
          <button
            className="context-item"
            onClick={() => {
              handleDownload(contextMenu.file);
              setContextMenu(null);
            }}
          >
            <span className="ci-left">
              <Download className="ic" size={13} /> 下载
            </span>
          </button>
          {(adminMode || isOwnFile(contextMenu.file)) && (
            <>
              <div className="context-sep" />
              <button
                className="context-item danger"
                onClick={() => {
                  void handleDelete(contextMenu.file);
                  setContextMenu(null);
                }}
              >
                <span className="ci-left">
                  <Trash2 className="ic" size={13} /> 删除
                </span>
              </button>
            </>
          )}
        </div>
      )}
    </>
  );
}
