"use client";

import { useEffect, useRef, useState } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { useAuth } from "@/lib/auth";
import { landingFor } from "@/lib/landing";

interface GoogleCredentialResponse {
  credential: string;
}

interface GoogleAccountsId {
  initialize: (config: {
    client_id: string;
    callback: (response: GoogleCredentialResponse) => void;
  }) => void;
  renderButton: (
    parent: HTMLElement,
    options: {
      theme: string;
      size: string;
      shape: string;
      text: string;
      width?: number;
      locale?: string;
      logo_alignment?: string;
    },
  ) => void;
}

declare global {
  interface Window {
    google?: { accounts: { id: GoogleAccountsId } };
  }
}

const SCRIPT_SRC = "https://accounts.google.com/gsi/client";
let scriptPromise: Promise<void> | null = null;

function loadGoogleScript(): Promise<void> {
  if (window.google?.accounts?.id) return Promise.resolve();
  if (scriptPromise) return scriptPromise;

  scriptPromise = new Promise((resolve, reject) => {
    const script = document.createElement("script");
    script.src = SCRIPT_SRC;
    script.async = true;
    script.defer = true;
    script.onload = () => resolve();
    script.onerror = () => reject(new Error("Không tải được Google Sign-In."));
    document.head.appendChild(script);
  });
  return scriptPromise;
}

// Chỉ khởi tạo Google Sign-In một lần mỗi trang
let initializedClientId: string | null = null;
let currentHandler: ((credential: string) => void) | null = null;

function ensureInitialized(clientId: string) {
  if (initializedClientId === clientId || !window.google) return;
  window.google.accounts.id.initialize({
    client_id: clientId,
    callback: (response) => currentHandler?.(response.credential),
  });
  initializedClientId = clientId;
}

// Logo chữ G của Google
function GoogleLogo({ className }: { className?: string }) {
  return (
    <svg viewBox="0 0 48 48" aria-hidden className={className}>
      <path fill="#EA4335" d="M24 9.5c3.54 0 6.71 1.22 9.21 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5z" />
      <path fill="#4285F4" d="M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.26 5.48-4.78 7.18l7.73 6c4.51-4.18 7.09-10.36 7.09-17.65z" />
      <path fill="#FBBC05" d="M10.53 28.59c-.48-1.45-.76-2.99-.76-4.59s.27-3.14.76-4.59l-7.98-6.19C.92 16.46 0 20.12 0 24c0 3.88.92 7.54 2.56 10.78l7.97-6.19z" />
      <path fill="#34A853" d="M24 48c6.48 0 11.93-2.13 15.89-5.81l-7.73-6c-2.15 1.45-4.92 2.3-8.16 2.3-6.26 0-11.57-4.22-13.47-9.91l-7.98 6.19C6.51 42.62 14.62 48 24 48z" />
    </svg>
  );
}

// Google chỉ vẽ nút rộng từ 200 tới 400px
const GSI_MIN_WIDTH = 200;
const GSI_MAX_WIDTH = 400;

// Nút đăng nhập Google, tự ẩn khi chưa cấu hình client ID
export function GoogleSignInButton() {
  const { signInWithGoogle } = useAuth();
  const router = useRouter();
  const params = useSearchParams();
  const next = params.get("next");
  const wrapRef = useRef<HTMLDivElement>(null);
  const containerRef = useRef<HTMLDivElement>(null);
  const [error, setError] = useState<string | null>(null);
  const [ready, setReady] = useState(false);

  const clientId = process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID;

  // Cập nhật handler của nút đang hiển thị
  useEffect(() => {
    const handler = async (credential: string) => {
      setError(null);
      try {
        const roles = await signInWithGoogle(credential);
        router.replace(await landingFor(roles, next));
      } catch {
        setError("Không đăng nhập được bằng Google. Thử lại sau.");
      }
    };
    currentHandler = handler;
    return () => {
      if (currentHandler === handler) currentHandler = null;
    };
  }, [next, router, signInWithGoogle]);

  useEffect(() => {
    if (!clientId || !containerRef.current) return;
    let cancelled = false;

    loadGoogleScript()
      .then(() => {
        const container = containerRef.current;
        if (cancelled || !window.google || !container) return;

        ensureInitialized(clientId);
        const available = wrapRef.current?.clientWidth ?? GSI_MAX_WIDTH;
        const width = Math.max(GSI_MIN_WIDTH, Math.min(GSI_MAX_WIDTH, Math.floor(available)));
        container.innerHTML = "";
        window.google.accounts.id.renderButton(container, {
          theme: "outline",
          size: "large",
          shape: "rectangular",
          text: "signin_with",
          width,
          locale: "vi",
          logo_alignment: "center",
        });
        setReady(true);
      })
      .catch(() => setError("Không tải được Google Sign-In."));

    return () => {
      cancelled = true;
    };
  }, [clientId]);

  if (!clientId) return null;

  return (
    <div ref={wrapRef} className="w-full">
      <div className="relative flex min-h-[44px] w-full justify-center">
        <div ref={containerRef} />
        {!ready && !error && (
          <div
            aria-hidden
            className="pointer-events-none absolute inset-y-0 flex w-full max-w-[400px] items-center justify-center gap-3 rounded border border-[#dadce0] bg-white text-[14px] font-medium text-[#3c4043]"
          >
            <GoogleLogo className="size-[18px]" />
            Đang tải Google…
          </div>
        )}
      </div>
      {error && <p className="mt-2 text-center text-[12px] text-coral-deep">{error}</p>}
    </div>
  );
}
