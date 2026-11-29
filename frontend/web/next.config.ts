import type { NextConfig } from "next";

// Địa chỉ API Gateway; trình duyệt gọi /api/* rồi Next chuyển tiếp sang đây để tránh lỗi CORS
const gateway = process.env.API_GATEWAY_URL ?? "http://localhost:8080";

const nextConfig: NextConfig = {
  // Đóng gói server tối giản để image Docker nhẹ hơn
  output: "standalone",

  async rewrites() {
    return [{ source: "/api/:path*", destination: `${gateway}/:path*` }];
  },

  // Chuyển hướng tạm thời các đường dẫn cũ của khách hàng sang trang mới
  async redirects() {
    const moved: Array<[string, string]> = [
      ["/customer/shop", "/products"],
      ["/customer/cart", "/cart"],
      ["/customer/orders/:id", "/user/orders/:id"],
      ["/customer/orders", "/user/orders"],
      ["/customer/pets", "/user/pets"],
      ["/customer/appointments/create", "/appointments/create"],
      ["/customer/appointments", "/user/appointments"],
      ["/customer", "/"],
      // Các trang tài khoản khách hàng chuyển về khu /user
      ["/account/settings", "/user/settings"],
      ["/account", "/user"],
      ["/pets/:id", "/user/pets/:id"],
      ["/pets", "/user/pets"],
      ["/orders/:id", "/user/orders/:id"],
      ["/orders", "/user/orders"],
      ["/appointments/:id((?!create$)[^/]+)", "/user/appointments/:id"],
      ["/appointments", "/user/appointments"],
    ];

    return moved.map(([source, destination]) => ({ source, destination, permanent: false }));
  },
};

export default nextConfig;
