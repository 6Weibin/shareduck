import { useEffect, useRef, type ReactNode } from "react";
import { Maximize2, Minus, X } from "lucide-react";
import type { WindowName, WindowState } from "./useWindowManager";

interface WindowControlsProps {
  onClose: () => void;
  onMinimize: () => void;
  onMaximize: () => void;
  canMaximize?: boolean;
}

export function WindowControls({ onClose, onMinimize, onMaximize, canMaximize = true }: WindowControlsProps) {
  return (
    <div className="window-controls" role="group" aria-label="窗口控制">
      <button className="wc wc-close" onClick={onClose} aria-label="关闭" title="关闭">
        <X size={12} />
      </button>
      <button className="wc wc-min" onClick={onMinimize} aria-label="最小化" title="最小化">
        <Minus size={12} />
      </button>
      <button
        className="wc wc-max"
        onClick={onMaximize}
        aria-label="最大化"
        title="最大化"
        disabled={!canMaximize}
      >
        <Maximize2 size={12} />
      </button>
    </div>
  );
}

interface WindowFrameProps {
  name: WindowName;
  className: string;
  title: string;
  state: WindowState;
  active: boolean;
  canMaximize?: boolean;
  onFocus: () => void;
  children: ReactNode;
}

export default function WindowFrame({
  name,
  className,
  title,
  state,
  active,
  canMaximize = true,
  onFocus,
  children,
}: WindowFrameProps) {
  const ref = useRef<HTMLElement | null>(null);

  useEffect(() => {
    const win = ref.current;
    if (!win) return;
    const handles = Array.from(win.querySelectorAll<HTMLElement>("[data-drag-handle]"));
    const cleanups: Array<() => void> = [];

    handles.forEach((handle) => {
      const onPointerDown = (e: PointerEvent) => {
        if (e.button !== 0) return;
        const target = e.target as HTMLElement;
        if (target.closest("button,input,textarea,label,.search-field,.segmented,.window-controls,.window-title,select")) {
          return;
        }
        if (state.maximized) return;
        onFocus();

        const rect = win.getBoundingClientRect();
        const baseLeft = rect.left;
        const baseTop = rect.top;
        let left = baseLeft;
        let top = baseTop;
        let raf = 0;
        let moved = false;
        const startX = e.clientX;
        const startY = e.clientY;

        win.style.animation = "none";
        win.classList.add("dragging");
        win.style.willChange = "transform";

        const paint = () => {
          raf = 0;
          win.style.transform = `translate3d(${left - baseLeft}px,${top - baseTop}px,0)`;
        };

        const onMove = (ev: PointerEvent) => {
          left = Math.max(0, Math.min(baseLeft + (ev.clientX - startX), window.innerWidth - 120));
          top = Math.max(28, Math.min(baseTop + (ev.clientY - startY), window.innerHeight - 80));
          moved = true;
          if (!raf) raf = requestAnimationFrame(paint);
        };

        const onEnd = () => {
          if (raf) {
            cancelAnimationFrame(raf);
            raf = 0;
          }
          if (moved) {
            win.style.left = `${left}px`;
            win.style.top = `${top}px`;
            win.style.width = `${rect.width}px`;
            win.style.height = `${rect.height}px`;
            win.style.right = "auto";
            win.style.bottom = "auto";
            win.style.margin = "0";
          }
          win.style.transform = "";
          win.style.willChange = "";
          win.classList.remove("dragging");
          handle.removeEventListener("pointermove", onMove);
          handle.removeEventListener("pointerup", onEnd);
          handle.removeEventListener("pointercancel", onEnd);
        };

        handle.setPointerCapture(e.pointerId);
        handle.addEventListener("pointermove", onMove);
        handle.addEventListener("pointerup", onEnd);
        handle.addEventListener("pointercancel", onEnd);
      };

      handle.addEventListener("pointerdown", onPointerDown);
      cleanups.push(() => handle.removeEventListener("pointerdown", onPointerDown));
    });

    return () => cleanups.forEach((cleanup) => cleanup());
  }, [onFocus, state.maximized]);

  useEffect(() => {
    if (!state.open && ref.current) {
      ref.current.style.animation = "";
    }
  }, [state.open]);

  const classes = [
    "window",
    className,
    state.open ? "" : "hidden",
    state.minimized ? "minimized" : "",
    state.maximized ? "maximized" : "",
    active ? "active" : "",
  ].filter(Boolean).join(" ");

  return (
    <section
      ref={ref}
      id={`win-${name}`}
      data-app={name}
      data-window-title={title}
      className={classes}
      style={{ zIndex: state.z }}
      onPointerDown={onFocus}
    >
      {children}
    </section>
  );
}
