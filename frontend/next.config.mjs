/** @type {import('next').NextConfig} */
const nextConfig = {
  reactStrictMode: true,
  eslint: {
    // Không chặn build vì lint (đã có script `npm run lint` riêng).
    ignoreDuringBuilds: true,
  },
  async rewrites() {
    // Proxy tùy chọn để tránh CORS khi dev (không bắt buộc — gateway đã bật CORS).
    // Frontend mặc định gọi trực tiếp NEXT_PUBLIC_API_BASE_URL.
    return [];
  },
};

export default nextConfig;
