"use client";

import { useEffect, useState } from "react";
import { http } from "@/lib/api";
import { isAbsoluteUrl } from "@/lib/api/client";

// Tải ảnh cần token và trả về blob URL
export function useAuthedImage(path: string | null | undefined): string | null {
  const [loaded, setLoaded] = useState<{ path: string; src: string } | null>(null);

  const direct = !!path && isAbsoluteUrl(path);

  useEffect(() => {
    if (!path || direct) return;

    let cancelled = false;
    let objectUrl: string | null = null;

    http
      .getBlob(path)
      .then((blob) => {
        if (cancelled) return;
        objectUrl = URL.createObjectURL(blob);
        setLoaded({ path, src: objectUrl });
      })
      .catch(() => {
        if (!cancelled) setLoaded(null);
      });

    return () => {
      cancelled = true;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [path, direct]);

  if (path && direct) return path;

  // Path đổi mà ảnh mới chưa về thì trả null
  return path && loaded?.path === path ? loaded.src : null;
}
