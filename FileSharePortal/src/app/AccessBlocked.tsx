import { ShieldOff } from "lucide-react";

export default function AccessBlocked() {
  return (
    <div
      style={{
        position: "fixed",
        inset: 0,
        zIndex: 9999,
        display: "flex",
        alignItems: "center",
        justifyContent: "center",
        padding: 24,
        background:
          "radial-gradient(900px 680px at 50% 30%, rgba(36,42,78,.9), rgba(6,8,16,.98))",
        color: "#fff",
        fontFamily:
          '-apple-system, BlinkMacSystemFont, "SF Pro Text", "Helvetica Neue", "PingFang SC", sans-serif',
      }}
    >
      <div style={{ textAlign: "center", maxWidth: 380 }}>
        <div
          style={{
            width: 78,
            height: 78,
            borderRadius: 22,
            display: "grid",
            placeItems: "center",
            margin: "0 auto 20px",
            background: "rgba(255,59,48,.16)",
            color: "#ff6b61",
            border: "1px solid rgba(255,255,255,.14)",
          }}
        >
          <ShieldOff size={36} />
        </div>
        <h1 style={{ margin: 0, fontSize: 26, letterSpacing: "-0.5px" }}>访问受限</h1>
        <p style={{ margin: "12px 0 0", fontSize: 13, lineHeight: 1.7, color: "rgba(255,255,255,.62)" }}>
          当前设备 IP 已被管理员加入黑名单，无法继续访问共享空间。
          <br />
          如需恢复，请联系管理员移出黑名单。
        </p>
        <button
          onClick={() => window.location.reload()}
          style={{
            marginTop: 24,
            height: 38,
            padding: "0 18px",
            borderRadius: 10,
            border: "1px solid rgba(255,255,255,.2)",
            background: "rgba(255,255,255,.12)",
            color: "#fff",
            fontSize: 12,
            cursor: "pointer",
          }}
        >
          重新检查
        </button>
      </div>
    </div>
  );
}
