import Link from "next/link";
import type { AnchorHTMLAttributes, ButtonHTMLAttributes, ReactNode } from "react";
import { cn } from "@/lib/utils/cn";

// Kiểu nút của website khách hàng

const BUTTON_VARIANT = {
  // Nút chính màu san hô
  primary: "bg-coral-deep text-white hover:bg-[#b3361f] disabled:bg-coral-deep/45",
  teal: "bg-teal text-white hover:bg-teal-deep disabled:bg-teal/45",
  outline: "border border-mist bg-white text-pine hover:border-teal hover:bg-mint",
  // Dùng trên nền tối
  light: "bg-white text-pine hover:bg-mint",
} as const;

const BUTTON_SIZE = {
  sm: "h-10 px-4 text-[15px]",
  md: "h-12 px-6 text-[16px]",
  lg: "h-14 px-8 text-[17px]",
} as const;

const buttonBase =
  "inline-flex shrink-0 items-center justify-center gap-2 rounded-full font-medium " +
  "transition-[background-color,border-color,transform] duration-200 [transition-timing-function:var(--ease)] " +
  "active:translate-y-px disabled:cursor-not-allowed disabled:active:translate-y-0";

export interface SiteButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: keyof typeof BUTTON_VARIANT;
  size?: keyof typeof BUTTON_SIZE;
  loading?: boolean;
}

export function SiteButton({
  variant = "primary",
  size = "md",
  loading,
  disabled,
  className,
  children,
  ...props
}: SiteButtonProps) {
  return (
    <button
      disabled={disabled || loading}
      aria-busy={loading || undefined}
      className={cn(buttonBase, BUTTON_VARIANT[variant], BUTTON_SIZE[size], className)}
      {...props}
    >
      {loading && (
        <span
          aria-hidden
          className="size-4 animate-spin rounded-full border-2 border-current border-t-transparent"
        />
      )}
      {children}
    </button>
  );
}

export function ButtonLink({
  href,
  variant = "primary",
  size = "md",
  className,
  children,
  ...props
}: {
  href: string;
  variant?: keyof typeof BUTTON_VARIANT;
  size?: keyof typeof BUTTON_SIZE;
  children: ReactNode;
} & Omit<AnchorHTMLAttributes<HTMLAnchorElement>, "href">) {
  return (
    <Link
      href={href}
      className={cn(buttonBase, BUTTON_VARIANT[variant], BUTTON_SIZE[size], className)}
      {...props}
    >
      {children}
    </Link>
  );
}

// Một dải nội dung của trang
export function Section({
  tone = "white",
  id,
  className,
  children,
}: {
  tone?: "white" | "mint" | "peach" | "pine";
  id?: string;
  className?: string;
  children: ReactNode;
}) {
  const TONE = {
    white: "bg-white text-pine",
    mint: "bg-mint text-pine",
    peach: "bg-peach text-pine",
    pine: "bg-pine text-white",
  } as const;

  return (
    <section id={id} className={cn("py-20 md:py-28", TONE[tone], className)}>
      <div className="mx-auto w-full max-w-[1200px] px-5 md:px-6">{children}</div>
    </section>
  );
}

// Khung bọc nội dung bên trong
export function Container({
  className,
  children,
}: {
  className?: string;
  children: ReactNode;
}) {
  return (
    <div className={cn("mx-auto w-full max-w-[1200px] px-5 md:px-6", className)}>{children}</div>
  );
}

// Tiêu đề của một dải nội dung
export function SectionHead({
  title,
  lede,
  align = "left",
  tone = "dark",
  action,
}: {
  title: string;
  lede?: string;
  align?: "left" | "center";
  tone?: "dark" | "light";
  action?: ReactNode;
}) {
  return (
    <div
      className={cn(
        "mb-12 flex flex-wrap items-end gap-x-8 gap-y-4",
        align === "center" && "flex-col items-center text-center",
      )}
    >
      <div className={cn("min-w-0 flex-1", align === "center" && "flex-none")}>
        <h2 className="t-h2">{title}</h2>
        {lede && (
          <p
            className={cn(
              "measure t-lede mt-4",
              tone === "light" ? "text-white/75" : "text-stone",
              align === "center" && "mx-auto",
            )}
          >
            {lede}
          </p>
        )}
      </div>
      {action}
    </div>
  );
}

// Dấu chân lấy từ logo, dùng thay ảnh trống
export function PawMark({ className }: { className?: string }) {
  return (
    <svg viewBox="0 0 200 200" aria-hidden className={className} fill="currentColor">
      <ellipse cx="100" cy="117" rx="40" ry="35" />
      <circle cx="57" cy="73" r="16" />
      <circle cx="81" cy="51" r="17" />
      <circle cx="119" cy="51" r="17" />
      <circle cx="143" cy="73" r="16" />
    </svg>
  );
}

// Mái vòm thay cho ảnh chưa có
export function ArchPlaceholder({
  tone = 0,
  className,
  small,
}: {
  // Số dùng để chọn màu nền
  tone?: number;
  className?: string;
  small?: boolean;
}) {
  // Các cặp màu nền và đĩa tròn
  const TONES = [
    { skin: "bg-mint", disc: "bg-teal/12", paw: "text-teal/55" },
    { skin: "bg-peach", disc: "bg-coral/12", paw: "text-coral/60" },
    { skin: "bg-mist", disc: "bg-pine/8", paw: "text-pine/45" },
  ];
  const t = TONES[Math.abs(tone) % TONES.length];

  return (
    <div
      className={cn(
        small ? "arch-sm" : "arch",
        "relative flex items-center justify-center",
        t.skin,
        className,
      )}
    >
      <span
        aria-hidden
        className={cn("absolute aspect-square w-[58%] rounded-full", t.disc)}
      />
      <PawMark className={cn("relative w-[30%] max-w-28", t.paw)} />
    </div>
  );
}
