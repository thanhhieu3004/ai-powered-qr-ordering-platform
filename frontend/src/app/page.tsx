'use client';

import Link from 'next/link';
import { CalendarCheck, ChefHat, ClipboardList, CreditCard, Sparkles, UtensilsCrossed } from 'lucide-react';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { useAuth } from '@/providers/auth-provider';

const FEATURES = [
  {
    href: '/menu',
    title: 'Thực đơn & tìm món AI',
    description: 'Xem món, combo và tìm theo mô tả tự nhiên (RAG).',
    icon: <UtensilsCrossed className="h-5 w-5" />,
  },
  {
    href: '/booking',
    title: 'Đặt bàn',
    description: 'Tìm bàn trống theo giờ/số khách và đặt bàn tức thì.',
    icon: <CalendarCheck className="h-5 w-5" />,
  },
  {
    href: '/orders',
    title: 'Gọi món & thanh toán',
    description: 'Tạo đơn, thêm món, xác nhận và thanh toán VNPay/MoMo.',
    icon: <ClipboardList className="h-5 w-5" />,
  },
  {
    href: '/ai',
    title: 'Trợ lý AI',
    description: 'Chat streaming với AI, tự động gọi công cụ đặt bàn/menu.',
    icon: <Sparkles className="h-5 w-5" />,
  },
  {
    href: '/kds',
    title: 'Kitchen Display',
    description: 'Màn hình bếp realtime (SSE) cho nhân viên.',
    icon: <ChefHat className="h-5 w-5" />,
  },
  {
    href: '/admin',
    title: 'Quản trị',
    description: 'Quản lý món, danh mục, combo và review.',
    icon: <CreditCard className="h-5 w-5" />,
  },
];

export default function HomePage() {
  const { user } = useAuth();

  return (
    <div className="space-y-10">
      <section className="overflow-hidden rounded-2xl bg-gradient-to-br from-brand-500 to-brand-700 px-6 py-12 text-white sm:px-10">
        <p className="mb-2 inline-flex rounded-full bg-white/20 px-3 py-1 text-xs font-medium">
          Microservices · gRPC · Kafka · RAG · MCP
        </p>
        <h1 className="max-w-2xl text-3xl font-bold sm:text-4xl">
          Đặt bàn và gọi món cho nhà hàng, tất cả trong một giao diện.
        </h1>
        <p className="mt-3 max-w-2xl text-white/80">
          {user
            ? `Xin chào ${user.displayName ?? user.username}, bắt đầu khám phá thực đơn hoặc đặt bàn ngay.`
            : 'Đăng nhập bằng tài khoản demo để đặt bàn, gọi món và trải nghiệm trợ lý AI.'}
        </p>
        <div className="mt-6 flex flex-wrap gap-3">
          <Link
            href="/menu"
            className="rounded-lg bg-white px-5 py-2.5 text-sm font-semibold text-brand-700 hover:bg-brand-50"
          >
            Xem thực đơn
          </Link>
          {!user && (
            <Link
              href="/login"
              className="rounded-lg border border-white/40 px-5 py-2.5 text-sm font-semibold text-white hover:bg-white/10"
            >
              Đăng nhập
            </Link>
          )}
        </div>
      </section>

      <section>
        <h2 className="mb-4 text-lg font-semibold text-slate-900">Chức năng chính</h2>
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {FEATURES.map((f) => (
            <Link key={f.href} href={f.href}>
              <Card className="h-full transition hover:border-brand-300 hover:shadow-md">
                <CardHeader className="flex-row items-center gap-3">
                  <span className="flex h-10 w-10 items-center justify-center rounded-lg bg-brand-50 text-brand-600">
                    {f.icon}
                  </span>
                  <CardTitle>{f.title}</CardTitle>
                </CardHeader>
                <CardContent>
                  <p className="text-sm text-slate-500">{f.description}</p>
                </CardContent>
              </Card>
            </Link>
          ))}
        </div>
      </section>

      <section className="rounded-xl border border-slate-200 bg-white p-5">
        <h2 className="mb-3 text-lg font-semibold text-slate-900">Tài khoản demo</h2>
        <div className="grid gap-3 text-sm sm:grid-cols-3">
          <div className="rounded-lg bg-slate-50 p-3">
            <p className="font-medium text-slate-800">customer / customer</p>
            <p className="text-slate-500">Khách hàng (CUSTOMER)</p>
          </div>
          <div className="rounded-lg bg-slate-50 p-3">
            <p className="font-medium text-slate-800">waiter / waiter</p>
            <p className="text-slate-500">Phục vụ (WAITER) — dùng được KDS</p>
          </div>
          <div className="rounded-lg bg-slate-50 p-3">
            <p className="font-medium text-slate-800">admin / admin</p>
            <p className="text-slate-500">Quản trị (ADMIN) — mọi chức năng</p>
          </div>
        </div>
      </section>
    </div>
  );
}
