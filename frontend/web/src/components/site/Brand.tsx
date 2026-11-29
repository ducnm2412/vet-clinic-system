import Link from "next/link";
import { cn } from "@/lib/utils/cn";

// Biểu tượng logo vẽ bằng SVG nội tuyến
export function BrandMark({ className }: { className?: string }) {
  return (
    <svg viewBox="0 0 200 200" role="img" aria-label="Vet Clinic" className={className}>
      <circle cx="100" cy="100" r="96" fill="var(--teal)" />
      <ellipse cx="100" cy="117" rx="40" ry="35" fill="#fff" />
      <circle cx="57" cy="73" r="16" fill="#fff" />
      <circle cx="81" cy="51" r="17" fill="#fff" />
      <circle cx="119" cy="51" r="17" fill="#fff" />
      <circle cx="143" cy="73" r="16" fill="#fff" />
      <circle cx="149" cy="149" r="32" fill="var(--coral)" stroke="#fff" strokeWidth="7" />
      <rect x="140" y="133" width="19" height="32" rx="3.5" fill="#fff" />
      <rect x="133" y="140" width="32" height="19" rx="3.5" fill="#fff" />
    </svg>
  );
}

export function BrandLockup({
  tone = "dark",
  className,
}: {
  tone?: "dark" | "light";
  className?: string;
}) {
  return (
    <Link
      href="/"
      className={cn("inline-flex shrink-0 items-center gap-2.5 whitespace-nowrap", className)}
      aria-label="Vet Clinic, về trang chủ"
    >
      <BrandMark className="size-9 shrink-0" />
      {/* Màn hình nhỏ chỉ hiện biểu tượng, ẩn chữ */}
      <span
        className={cn(
          "hidden font-[family-name:var(--font-brand)] text-[19px] font-semibold tracking-tight sm:inline",
          tone === "light" ? "text-white" : "text-pine",
        )}
      >
        Vet Clinic
      </span>
    </Link>
  );
}
