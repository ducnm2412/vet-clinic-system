// Tách câu trả lời chatbot thành chữ và liên kết nội bộ

export type ChatSegment = { type: "text"; text: string } | { type: "link"; text: string; href: string };

const LINK = /\[([^\]\n]{1,80})\]\(([^)\s]{1,200})\)/g;

// Kiểm tra đường dẫn nội bộ an toàn
export function isInternalPath(href: string): boolean {
  return href.startsWith("/") && !href.startsWith("//") && /^\/[A-Za-z0-9/_\-.?=&%#]*$/.test(href);
}

export function splitChatText(content: string): ChatSegment[] {
  const segments: ChatSegment[] = [];
  let last = 0;
  for (const match of content.matchAll(LINK)) {
    const [whole, text, href] = match;
    if (!isInternalPath(href)) continue; // Liên kết lạ thì giữ nguyên như chữ
    const start = match.index ?? 0;
    if (start > last) segments.push({ type: "text", text: content.slice(last, start) });
    segments.push({ type: "link", text, href });
    last = start + whole.length;
  }
  if (last < content.length) segments.push({ type: "text", text: content.slice(last) });
  return segments;
}
