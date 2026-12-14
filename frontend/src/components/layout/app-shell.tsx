import { Navbar } from './navbar';
import { GlobalCustomerAiChat } from '@/components/customer-ai-chat';

export function AppShell({ children }: { children: React.ReactNode }) {
  return (
    <div className="flex min-h-screen flex-col">
      <Navbar />
      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-6">{children}</main>
      <footer className="border-t border-slate-200 bg-white py-4 text-center text-xs text-slate-400">
        AI-Powered QR Ordering Platform · Frontend demo
      </footer>
      {/* Trợ lý AI cho toàn bộ client: khách vãng lai + khách đã quét QR đều dùng được. */}
      <GlobalCustomerAiChat />
    </div>
  );
}
