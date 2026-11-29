// Đường dẫn của lần tải trang đầu tiên
const initialPath = typeof window === "undefined" ? "" : window.location.pathname + window.location.search;

let consumed = false;

// Trả true đúng một lần nếu lần tải đầu là path
export function consumeInitialLoadAt(path: string): boolean {
  if (consumed) return false;
  consumed = true;
  return initialPath === path;
}
