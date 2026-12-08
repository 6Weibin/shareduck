import { useEffect, useState, type ReactNode } from "react";
import { Download, FileQuestion, Trash2 } from "lucide-react";
import { fetchAdminBlob } from "../lib/adminApi";
import { formatBytes, formatDate, canPreviewFile, getFileExtension } from "../lib/format";
import type { SharedFile } from "../lib/types";

interface QuickLookProps {
  controls: ReactNode;
  file: SharedFile | null;
  isOwn: boolean;
  onDownload: (file: SharedFile) => void;
  onDelete: (file: SharedFile) => void;
}

export default function QuickLook({ controls, file, isOwn, onDownload, onDelete }: QuickLookProps) {
  const extension = file ? getFileExtension(file.name) : "";
  const previewable = file ? canPreviewFile(file) : false;
  const [adminPreviewSrc, setAdminPreviewSrc] = useState<string | null>(null);
  const [previewLoading, setPreviewLoading] = useState(false);

  useEffect(() => {
    let cancelled = false;
    let objectUrl: string | null = null;
    setAdminPreviewSrc(null);
    if (file?.adminFile && file.previewUrl) {
      setPreviewLoading(true);
      fetchAdminBlob(file.previewUrl)
        .then((blob) => {
          if (cancelled) return;
          objectUrl = URL.createObjectURL(blob);
          setAdminPreviewSrc(objectUrl);
        })
        .catch(() => {
          if (!cancelled) setAdminPreviewSrc(null);
        })
        .finally(() => {
          if (!cancelled) setPreviewLoading(false);
        });
    } else {
      setPreviewLoading(false);
    }
    return () => {
      cancelled = true;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [file]);

  const previewUrl = file?.adminFile ? adminPreviewSrc : file?.previewUrl;

  return (
    <>
      <div className="window-toolbar window-drag" data-drag-handle>
        {controls}
        <div className="window-title" id="ql-title">
          {file?.name ?? "快速预览"}
        </div>
        <div className="toolbar-spacer" />
        {file && (
          <button className="icon-btn" title="下载" onClick={() => onDownload(file)}>
            <Download className="ic" size={16} />
          </button>
        )}
      </div>

      {!file ? (
        <div className="ql-preview">
          <div className="finder-empty">
            <FileQuestion className="ic" size={42} />
            <h4>选择一个文件</h4>
            <p>在文件共享中双击任意文件即可快速预览</p>
          </div>
        </div>
      ) : (
        <div id="quicklook-content">
          <div className="ql-preview ql-real">
            {previewLoading && <div className="ql-loading">正在加载预览…</div>}
            {!previewLoading && previewable && file.type === "images" && previewUrl && (
              <img className="ql-image" src={previewUrl} alt={file.name} />
            )}
            {!previewLoading && previewable && file.type === "videos" && previewUrl && (
              <video className="ql-video" src={previewUrl} controls autoPlay />
            )}
            {!previewLoading && previewable && extension === "pdf" && previewUrl && (
              <iframe className="ql-frame" src={previewUrl} title={file.name} />
            )}
            {!previewLoading &&
              previewable &&
              extension !== "pdf" &&
              file.type !== "images" &&
              file.type !== "videos" &&
              previewUrl && (
                <iframe className="ql-frame ql-html" src={previewUrl} title={file.name} sandbox="" />
              )}
            {!previewLoading && !previewable && (
              <div className="ql-media dark">
                <FileQuestion className="ic" />
                <span>该类型暂不支持预览，可下载后查看</span>
              </div>
            )}
          </div>
          <div className="ql-meta">
            <div>
              <div className="ql-name">{file.name}</div>
              <div className="ql-sub">
                {formatBytes(file.size)} · {file.uploader} · {formatDate(file.uploadedAt)}
              </div>
            </div>
            <div className="ql-actions">
              {isOwn && (
                <button className="btn-ghost" onClick={() => onDelete(file)}>
                  <Trash2 className="ic" size={13} />
                  删除
                </button>
              )}
              <button className="btn-accent" onClick={() => onDownload(file)}>
                <Download className="ic" size={13} />
                下载
              </button>
            </div>
          </div>
        </div>
      )}
    </>
  );
}
