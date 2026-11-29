// Mở link thanh toán trong web hoặc trang ngoài
export function goToPaymentUrl(router: { push: (href: string) => void }, url: string): void {
  if (url.startsWith("/")) router.push(url);
  else window.location.assign(url);
}
