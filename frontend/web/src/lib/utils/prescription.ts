// Gợi ý số lượng thuốc từ tần suất và số ngày
export function suggestQuantity(frequency: string, durationDays: number | null): number {
  const text = frequency.toLowerCase();
  const days = durationDays && durationDays > 0 ? durationDays : 1;

  // Dạng mỗi N giờ
  const everyHours = /m[ỗo]i\s*(\d+)\s*gi/.exec(text);
  if (everyHours) {
    const hours = Number(everyHours[1]);
    if (hours > 0 && hours <= 24) return Math.max(1, Math.floor(24 / hours)) * days;
  }

  // Dạng N lần, lấy số đầu tiên
  const times = /(\d+)(?:\s*[-–]\s*\d+)?\s*lần/.exec(text);
  if (!times) return 1;
  const perDay = Number(times[1]);
  if (perDay < 1) return 1;
  // Không có chữ ngày thì là tổng số lần
  return text.includes("ngày") ? perDay * days : perDay;
}
