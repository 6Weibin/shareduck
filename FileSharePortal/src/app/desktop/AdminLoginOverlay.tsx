import { useEffect, useRef, useState, type FormEvent } from "react";
import { ArrowLeft, ArrowRight, Lock } from "lucide-react";
import { adminLogin } from "../lib/adminApi";
import { ApiError } from "../lib/api";

interface AdminLoginOverlayProps {
  open: boolean;
  expired: boolean;
  onClose: () => void;
  onSuccess: (token: string) => void;
}

export default function AdminLoginOverlay({ open, expired, onClose, onSuccess }: AdminLoginOverlayProps) {
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const inputRef = useRef<HTMLInputElement | null>(null);

  useEffect(() => {
    if (!open) return;
    setPassword("");
    setError(expired ? "管理员会话已过期，请重新登录" : "");
    setSubmitting(false);
    const timer = window.setTimeout(() => inputRef.current?.focus(), 120);
    return () => window.clearTimeout(timer);
  }, [expired, open]);

  if (!open) return null;

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (submitting) return;
    if (!password.trim()) {
      setError("请输入管理员密码");
      return;
    }
    setSubmitting(true);
    setError("");
    try {
      const session = await adminLogin(password);
      onSuccess(session.token);
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message);
      } else {
        setError(err instanceof Error ? err.message : "登录失败");
      }
      setPassword("");
      inputRef.current?.focus();
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="login-screen admin-login-screen" id="admin-login-screen">
      <div className="login-card">
        <div className="login-avatar-wrap">
          <span className="login-avatar">管</span>
          <span className="login-badge">
            <Lock className="ic" size={11} />
          </span>
        </div>
        <form className="login-form" onSubmit={submit}>
          <div className="login-input-wrap">
            <input
              ref={inputRef}
              type="password"
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              placeholder="管理员密码"
              autoComplete="current-password"
              disabled={submitting}
            />
            <button className="login-submit" type="submit" aria-label="登录" disabled={submitting}>
              <ArrowRight className="ic" size={15} />
            </button>
          </div>
          <div className="login-error">{error}</div>
        </form>
        <button className="login-guest" onClick={onClose}>
          <ArrowLeft className="ic" size={12} style={{ display: "inline-block", marginRight: 4 }} />
          返回桌面
        </button>
      </div>
    </div>
  );
}
