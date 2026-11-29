import type { Metadata } from "next";
import { Be_Vietnam_Pro, Bitter, Fraunces } from "next/font/google";
import "./globals.css";
import { Providers } from "./providers";

// Font chữ chính cho giao diện
const sans = Be_Vietnam_Pro({
  variable: "--font-sans",
  subsets: ["latin", "vietnamese"],
  weight: ["400", "500", "600"],
  display: "swap",
});

// Font tiêu đề kiểu slab serif
const display = Bitter({
  variable: "--font-display",
  subsets: ["latin", "vietnamese"],
  weight: ["500", "600"],
  display: "swap",
});

// Font tiêu đề cho website khách hàng
const brand = Fraunces({
  variable: "--font-brand",
  subsets: ["latin", "vietnamese"],
  axes: ["SOFT", "WONK", "opsz"],
  display: "swap",
});

export const metadata: Metadata = {
  title: {
    default: "Vet Clinic — Phòng khám thú y",
    template: "%s · Vet Clinic",
  },
  description:
    "Phòng khám thú y với đội ngũ bác sĩ giàu kinh nghiệm. Đặt lịch khám, mua đồ cho thú cưng và theo dõi hồ sơ sức khoẻ của bé nhà bạn.",
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html
      lang="vi"
      className={`${sans.variable} ${display.variable} ${brand.variable} h-full antialiased`}
    >
      <body className="min-h-full">
        <Providers>{children}</Providers>
      </body>
    </html>
  );
}
