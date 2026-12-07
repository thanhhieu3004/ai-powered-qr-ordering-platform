'use client';

import { useEffect } from 'react';
import { usePathname, useRouter } from 'next/navigation';
import { useAuth } from '@/providers/auth-provider';
import { EmptyState, Spinner } from '@/components/ui/misc';

export function RequireAuth({
  children,
  roles,
}: {
  children: React.ReactNode;
  roles?: string[];
}) {
  const { user, loading, hasRole } = useAuth();
  const router = useRouter();
  const pathname = usePathname();

  useEffect(() => {
    if (!loading && !user) {
      router.replace(`/login?redirect=${encodeURIComponent(pathname)}`);
    }
  }, [loading, user, router, pathname]);

  if (loading) {
    return (
      <div className="flex justify-center py-20">
        <Spinner className="h-8 w-8" />
      </div>
    );
  }
  if (!user) return null;
  if (roles && !hasRole(...roles)) {
    return (
      <EmptyState
        title="Không có quyền truy cập"
        description="Bạn cần đăng nhập bằng tài khoản có quyền phù hợp (ví dụ admin hoặc waiter)."
      />
    );
  }
  return <>{children}</>;
}
