"use client";

import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from "react";
import { useRouter } from "next/navigation";
import {
  SESSION_EXPIRED_EVENT,
  SESSION_REFRESHED_EVENT,
  authApi,
  getToken,
  readToken,
  refreshSession,
  setToken,
} from "@/lib/api";
import type { Role } from "@/types";

interface AuthState {
  email: string | null;
  userId: string | null;
  roles: Role[];
  // Đã khôi phục phiên lúc khởi động xong chưa
  ready: boolean;
  // Người dùng tự bấm đăng xuất
  signedOut: boolean;
  signIn: (email: string, password: string) => Promise<Role[]>;
  signInWithGoogle: (idToken: string) => Promise<Role[]>;
  signInWithFacebook: (accessToken: string) => Promise<Role[]>;
  signOut: () => void;
  hasRole: (...roles: Role[]) => boolean;
}

const AuthContext = createContext<AuthState | null>(null);

// Token và trạng thái sẵn sàng gộp chung một state
interface Session {
  token: string | null;
  ready: boolean;
  signedOut?: boolean;
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const router = useRouter();
  const [session, setSession] = useState<Session>({ token: null, ready: false });

  // Khôi phục phiên bằng refresh token khi khởi động
  useEffect(() => {
    let cancelled = false;
    refreshSession().finally(() => {
      if (!cancelled) setSession({ token: getToken(), ready: true });
    });
    return () => {
      cancelled = true;
    };
  }, []);

  // Lắng nghe sự kiện làm mới và hết hạn phiên
  useEffect(() => {
    function onRefreshed() {
      setSession((prev) => ({ ...prev, token: getToken() }));
    }
    function onExpired() {
      setSession((prev) => ({ ...prev, token: null }));
      const here = window.location.pathname + window.location.search;
      router.replace(`/login?next=${encodeURIComponent(here)}&expired=1`);
    }
    window.addEventListener(SESSION_REFRESHED_EVENT, onRefreshed);
    window.addEventListener(SESSION_EXPIRED_EVENT, onExpired);
    return () => {
      window.removeEventListener(SESSION_REFRESHED_EVENT, onRefreshed);
      window.removeEventListener(SESSION_EXPIRED_EVENT, onExpired);
    };
  }, [router]);

  const claims = useMemo(() => readToken(session.token), [session.token]);
  const roles = useMemo(() => claims?.roles ?? [], [claims]);

  const signIn = useCallback(async (email: string, password: string) => {
    const res = await authApi.login(email, password);
    setSession({ token: res.accessToken, ready: true });
    return readToken(res.accessToken)?.roles ?? [];
  }, []);

  const signInWithGoogle = useCallback(async (idToken: string) => {
    const res = await authApi.google(idToken);
    setSession({ token: res.accessToken, ready: true });
    return readToken(res.accessToken)?.roles ?? [];
  }, []);

  const signInWithFacebook = useCallback(async (accessToken: string) => {
    const res = await authApi.facebook(accessToken);
    setSession({ token: res.accessToken, ready: true });
    return readToken(res.accessToken)?.roles ?? [];
  }, []);

  const signOut = useCallback(() => {
    // Đăng xuất, xoá phiên ở máy ngay
    void authApi.logout();
    setToken(null);
    setSession((prev) => ({ ...prev, token: null, signedOut: true }));
  }, []);

  const hasRole = useCallback(
    (...wanted: Role[]) => wanted.some((r) => roles.includes(r)),
    [roles],
  );

  const value = useMemo<AuthState>(
    () => ({
      email: claims?.sub ?? null,
      userId: claims?.userId ?? null,
      roles,
      ready: session.ready,
      signedOut: session.signedOut === true,
      signIn,
      signInWithGoogle,
      signInWithFacebook,
      signOut,
      hasRole,
    }),
    [claims, roles, session.ready, session.signedOut, signIn, signInWithGoogle, signInWithFacebook, signOut, hasRole],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth phải nằm trong <AuthProvider>");
  return ctx;
}
