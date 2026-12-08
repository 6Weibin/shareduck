import { useCallback, useReducer } from "react";

export type WindowName = "finder" | "messages" | "activity" | "settings" | "about" | "quicklook";

export interface WindowState {
  open: boolean;
  minimized: boolean;
  maximized: boolean;
  z: number;
}

interface ManagerState {
  windows: Record<WindowName, WindowState>;
  active: WindowName | null;
  topZ: number;
}

type Action =
  | { type: "open"; name: WindowName }
  | { type: "close"; name: WindowName }
  | { type: "minimize"; name: WindowName }
  | { type: "maximize"; name: WindowName }
  | { type: "focus"; name: WindowName };

const initialWindows: Record<WindowName, WindowState> = {
  finder: { open: true, minimized: false, maximized: false, z: 10 },
  messages: { open: false, minimized: false, maximized: false, z: 11 },
  activity: { open: false, minimized: false, maximized: false, z: 12 },
  settings: { open: false, minimized: false, maximized: false, z: 13 },
  about: { open: false, minimized: false, maximized: false, z: 14 },
  quicklook: { open: false, minimized: false, maximized: false, z: 15 },
};

const initialState: ManagerState = {
  windows: initialWindows,
  active: "finder",
  topZ: 20,
};

function topVisible(windows: Record<WindowName, WindowState>): WindowName | null {
  const entries = (Object.keys(windows) as WindowName[])
    .filter((name) => windows[name].open && !windows[name].minimized)
    .sort((a, b) => windows[b].z - windows[a].z);
  return entries[0] ?? null;
}

function reducer(state: ManagerState, action: Action): ManagerState {
  switch (action.type) {
    case "open": {
      const z = state.topZ + 1;
      return {
        topZ: z,
        active: action.name,
        windows: {
          ...state.windows,
          [action.name]: {
            ...state.windows[action.name],
            open: true,
            minimized: false,
            z,
          },
        },
      };
    }
    case "close": {
      const windows = {
        ...state.windows,
        [action.name]: {
          ...state.windows[action.name],
          open: false,
          minimized: false,
          maximized: false,
        },
      };
      return {
        ...state,
        windows,
        active: state.active === action.name ? topVisible(windows) : state.active,
      };
    }
    case "minimize": {
      const windows = {
        ...state.windows,
        [action.name]: { ...state.windows[action.name], minimized: true },
      };
      return {
        ...state,
        windows,
        active: state.active === action.name ? topVisible(windows) : state.active,
      };
    }
    case "maximize": {
      if (action.name === "about" || action.name === "quicklook") return state;
      return {
        ...state,
        windows: {
          ...state.windows,
          [action.name]: {
            ...state.windows[action.name],
            maximized: !state.windows[action.name].maximized,
          },
        },
      };
    }
    case "focus": {
      if (!state.windows[action.name].open) return state;
      const z = state.topZ + 1;
      return {
        topZ: z,
        active: action.name,
        windows: {
          ...state.windows,
          [action.name]: { ...state.windows[action.name], z },
        },
      };
    }
    default:
      return state;
  }
}

export function useWindowManager() {
  const [state, dispatch] = useReducer(reducer, initialState);

  const open = useCallback((name: WindowName) => dispatch({ type: "open", name }), []);
  const close = useCallback((name: WindowName) => dispatch({ type: "close", name }), []);
  const minimize = useCallback((name: WindowName) => dispatch({ type: "minimize", name }), []);
  const maximize = useCallback((name: WindowName) => dispatch({ type: "maximize", name }), []);
  const focus = useCallback((name: WindowName) => dispatch({ type: "focus", name }), []);

  return { state, open, close, minimize, maximize, focus };
}
