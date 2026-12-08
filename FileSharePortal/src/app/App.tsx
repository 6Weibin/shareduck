import { useEffect, useState } from "react";
import { BLOCKED_EVENT } from "./lib/api";
import AccessBlocked from "./AccessBlocked";
import MobileApp from "./mobile/MobileApp";
import DesktopApp from "./desktop/DesktopApp";

const MOBILE_BREAKPOINT = 768;

function useIsMobile() {
  const [mobile, setMobile] = useState(
    () => typeof window !== "undefined" && window.innerWidth < MOBILE_BREAKPOINT,
  );
  useEffect(() => {
    const handleResize = () => setMobile(window.innerWidth < MOBILE_BREAKPOINT);
    window.addEventListener("resize", handleResize);
    return () => window.removeEventListener("resize", handleResize);
  }, []);
  return mobile;
}

export default function App() {
  const isMobile = useIsMobile();
  const [blocked, setBlocked] = useState(false);

  useEffect(() => {
    const handleBlocked = () => setBlocked(true);
    window.addEventListener(BLOCKED_EVENT, handleBlocked);
    return () => window.removeEventListener(BLOCKED_EVENT, handleBlocked);
  }, []);

  if (blocked) return <AccessBlocked />;
  return isMobile ? <MobileApp /> : <DesktopApp />;
}
