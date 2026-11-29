// Dựng mã QR VietQR từ mã tĩnh có sẵn

interface Tlv {
  tag: string;
  value: string;
}

function parseTlv(data: string): Tlv[] | null {
  const out: Tlv[] = [];
  let i = 0;
  while (i < data.length) {
    if (i + 4 > data.length) return null;
    const tag = data.slice(i, i + 2);
    const len = Number(data.slice(i + 2, i + 4));
    if (!Number.isInteger(len) || i + 4 + len > data.length) return null;
    out.push({ tag, value: data.slice(i + 4, i + 4 + len) });
    i += 4 + len;
  }
  return out;
}

function encodeTlv(items: Tlv[]): string {
  return items.map(({ tag, value }) => `${tag}${String(value.length).padStart(2, "0")}${value}`).join("");
}

// Tính CRC-16/CCITT-FALSE
function crc16(text: string): string {
  let crc = 0xffff;
  for (let i = 0; i < text.length; i++) {
    crc ^= text.charCodeAt(i) << 8;
    for (let bit = 0; bit < 8; bit++) {
      crc = crc & 0x8000 ? ((crc << 1) ^ 0x1021) & 0xffff : (crc << 1) & 0xffff;
    }
  }
  return crc.toString(16).toUpperCase().padStart(4, "0");
}

// Làm sạch nội dung chuyển khoản
export function sanitizeTransferContent(text: string): string {
  return text
    .normalize("NFD")
    .replace(/[̀-ͯ]/g, "")
    .replace(/đ/g, "d")
    .replace(/Đ/g, "D")
    .replace(/[^A-Za-z0-9 ]/g, "")
    .trim()
    .slice(0, 25);
}

// Tạo chuỗi QR, null khi cấu hình sai
export function buildTransferQrPayload(template: string, amount: number, content: string): string | null {
  if (!Number.isInteger(amount) || amount <= 0) return null;

  const items = parseTlv(template.trim());
  if (!items || items.length === 0 || items[0].tag !== "00") return null;

  const next: Tlv[] = [];
  for (const item of items) {
    // Bỏ CRC và số tiền cũ
    if (item.tag === "63" || item.tag === "54") continue;
    if (item.tag === "01") {
      // Đặt mã dùng một lần
      next.push({ tag: "01", value: "12" });
    } else if (item.tag === "62") {
      // Đặt lại nội dung chuyển khoản
      const sub = (parseTlv(item.value) ?? []).filter((s) => s.tag !== "08");
      const cleaned = sanitizeTransferContent(content);
      if (cleaned) sub.push({ tag: "08", value: cleaned });
      sub.sort((a, b) => a.tag.localeCompare(b.tag));
      next.push({ tag: "62", value: encodeTlv(sub) });
    } else {
      next.push(item);
    }
    // Chèn số tiền sau đơn vị tiền tệ
    if (item.tag === "53") next.push({ tag: "54", value: String(amount) });
  }

  if (!next.some((t) => t.tag === "62")) {
    const cleaned = sanitizeTransferContent(content);
    if (cleaned) next.push({ tag: "62", value: encodeTlv([{ tag: "08", value: cleaned }]) });
  }

  const body = encodeTlv(next) + "6304";
  return body + crc16(body);
}

// Kiểm tra CRC của chuỗi VietQR
export function hasValidCrc(payload: string): boolean {
  if (payload.length < 8) return false;
  return crc16(payload.slice(0, -4)) === payload.slice(-4).toUpperCase();
}
