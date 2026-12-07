'use client';

import { useRouter, useSearchParams } from 'next/navigation';
import { Suspense, useState } from 'react';
import { toast } from 'sonner';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input, Label } from '@/components/ui/field';
import { useAuth } from '@/providers/auth-provider';

const DEMO_ACCOUNTS = [
  { label: 'Customer', username: 'customer', password: 'customer' },
  { label: 'Waiter', username: 'waiter', password: 'waiter' },
  { label: 'Admin', username: 'admin', password: 'admin' },
];

function LoginForm() {
  const router = useRouter();
  const params = useSearchParams();
  const { login } = useAuth();
  const [username, setUsername] = useState('customer');
  const [password, setPassword] = useState('customer');
  const [submitting, setSubmitting] = useState(false);

  async function onSubmit(e: React.FormEvent) {
    e.preventDefault();
    setSubmitting(true);
    try {
      const user = await login(username, password);
      toast.success(`Đăng nhập thành công: ${user.displayName ?? user.username}`);
      const redirect = params.get('redirect') ?? '/';
      router.push(redirect);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Đăng nhập thất bại');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="mx-auto mt-10 max-w-md">
      <Card>
        <CardHeader>
          <CardTitle className="text-lg">Đăng nhập</CardTitle>
          <p className="text-sm text-slate-500">Xác thực qua Keycloak (realm restaurant-realm).</p>
        </CardHeader>
        <CardContent>
          <form onSubmit={onSubmit} className="space-y-4">
            <div>
              <Label htmlFor="username">Tên đăng nhập</Label>
              <Input
                id="username"
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                autoComplete="username"
                required
              />
            </div>
            <div>
              <Label htmlFor="password">Mật khẩu</Label>
              <Input
                id="password"
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                autoComplete="current-password"
                required
              />
            </div>
            <Button type="submit" className="w-full" loading={submitting}>
              Đăng nhập
            </Button>
          </form>

          <div className="mt-6 border-t border-slate-200 pt-4">
            <p className="mb-2 text-xs font-medium uppercase tracking-wide text-slate-400">
              Tài khoản demo
            </p>
            <div className="flex flex-wrap gap-2">
              {DEMO_ACCOUNTS.map((acc) => (
                <Button
                  key={acc.username}
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => {
                    setUsername(acc.username);
                    setPassword(acc.password);
                  }}
                >
                  {acc.label}
                </Button>
              ))}
            </div>
          </div>
        </CardContent>
      </Card>
    </div>
  );
}

export default function LoginPage() {
  return (
    <Suspense fallback={null}>
      <LoginForm />
    </Suspense>
  );
}
