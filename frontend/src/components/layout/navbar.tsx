'use client';

import Link from 'next/link';
import { usePathname } from 'next/navigation';
import { useState } from 'react';
import { ChefHat, LogOut, Menu as MenuIcon, Settings, Sparkles, UtensilsCrossed, X } from 'lucide-react';
import { cn } from '@/lib/utils';
import { useAuth } from '@/providers/auth-provider';
import { Button } from '@/components/ui/button';

interface NavItem {
  href: string;
  label: string;
  icon?: React.ReactNode;
  roles?: string[];
}

const NAV_ITEMS: NavItem[] = [
  { href: '/', label: 'Trang chủ' },
  { href: '/menu', label: 'Thực đơn' },
  { href: '/orders', label: 'Đơn hàng', roles: ['ADMIN', 'WAITER'] },
  // Trợ lý AI cho toàn bộ client: khách chưa đăng nhập dùng bản công khai chỉ-đọc,
  // nhân viên đã đăng nhập dùng bản đầy đủ (trang /ai tự phân nhánh theo đăng nhập).
  { href: '/ai', label: 'Trợ lý AI', icon: <Sparkles className="h-4 w-4" /> },
  { href: '/kds', label: 'Bếp', icon: <ChefHat className="h-4 w-4" />, roles: ['ADMIN', 'WAITER'] },
  { href: '/admin', label: 'Quản trị', icon: <Settings className="h-4 w-4" />, roles: ['ADMIN'] },
];

export function Navbar() {
  const pathname = usePathname();
  const { user, logout, hasRole } = useAuth();
  const [open, setOpen] = useState(false);

  const items = NAV_ITEMS.filter((item) => !item.roles || hasRole(...item.roles));

  return (
    <header className="sticky top-0 z-40 border-b border-slate-200 bg-white/90 backdrop-blur">
      <div className="mx-auto flex h-16 max-w-7xl items-center justify-between gap-4 px-4">
        <Link href="/" className="flex items-center gap-2 font-bold text-slate-900">
          <span className="flex h-9 w-9 items-center justify-center rounded-lg bg-brand-600 text-white">
            <UtensilsCrossed className="h-5 w-5" />
          </span>
          <span className="hidden sm:inline">QR Ordering</span>
        </Link>

        <nav className="hidden items-center gap-1 md:flex">
          {items.map((item) => {
            const active = pathname === item.href || (item.href !== '/' && pathname.startsWith(item.href));
            return (
              <Link
                key={item.href}
                href={item.href}
                className={cn(
                  'flex items-center gap-1.5 rounded-lg px-3 py-2 text-sm font-medium transition',
                  active ? 'bg-brand-50 text-brand-700' : 'text-slate-600 hover:bg-slate-100',
                )}
              >
                {item.icon}
                {item.label}
              </Link>
            );
          })}
        </nav>

        <div className="flex items-center gap-2">
          {user ? (
            <>
              <div className="hidden text-right sm:block">
                <p className="text-sm font-medium text-slate-800">{user.displayName ?? user.username}</p>
                <p className="text-xs text-slate-500">{user.roles.join(', ') || 'no role'}</p>
              </div>
              <Button variant="ghost" size="sm" onClick={logout} title="Đăng xuất">
                <LogOut className="h-4 w-4" />
                <span className="hidden sm:inline">Đăng xuất</span>
              </Button>
            </>
          ) : (
            <Link href="/login">
              <Button size="sm">Đăng nhập</Button>
            </Link>
          )}
          <button
            className="rounded-lg p-2 text-slate-600 hover:bg-slate-100 md:hidden"
            onClick={() => setOpen((v) => !v)}
            aria-label="Mở menu"
          >
            {open ? <X className="h-5 w-5" /> : <MenuIcon className="h-5 w-5" />}
          </button>
        </div>
      </div>

      {open && (
        <nav className="border-t border-slate-200 bg-white px-4 py-2 md:hidden">
          {items.map((item) => (
            <Link
              key={item.href}
              href={item.href}
              onClick={() => setOpen(false)}
              className="block rounded-lg px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100"
            >
              {item.label}
            </Link>
          ))}
        </nav>
      )}
    </header>
  );
}
