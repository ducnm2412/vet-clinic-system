import type { ReactNode } from "react";
import { SiteHeader } from "@/components/site/SiteHeader";
import { SiteFooter } from "@/components/site/SiteFooter";
import { ChatWidget } from "@/components/site/ChatWidget";

// Khung chung của website khách hàng
export default function SiteLayout({ children }: { children: ReactNode }) {
  return (
    <div className="flex min-h-dvh flex-col bg-white text-pine">
      <SiteHeader />
      <main className="flex-1">{children}</main>
      <SiteFooter />
      {/* Chatbot tư vấn luôn hiện */}
      <ChatWidget />
    </div>
  );
}
