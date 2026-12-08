import type { ReactNode } from "react";
import { Bird } from "lucide-react";

interface AboutProps {
  controls: ReactNode;
}

export default function About({ controls }: AboutProps) {
  return (
    <>
      <div className="window-toolbar window-drag" data-drag-handle>
        {controls}
        <div className="window-title">关于本应用</div>
      </div>
      <div className="about-body">
        <div className="about-icon">
          <Bird size={46} />
        </div>
        <h2>ShareDuck</h2>
        <p className="about-version">版本 1.0 · Desktop Workspace</p>
        <p className="about-desc">
          不需要账号的内网文件共享。
          <br />
          拖进来，发出去，就这么简单。
        </p>
        <div className="about-chips">
          <span>文件共享</span>
          <span>私享消息</span>
          <span>运行状态</span>
        </div>
        <div className="about-foot">© 2026 ShareDuck · 内网部署</div>
      </div>
    </>
  );
}
