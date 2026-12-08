'use client';

import { useState } from 'react';
import { Bot, RotateCcw, Send, Sparkles, X } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/field';
import { Spinner } from '@/components/ui/misc';
import { useCustomerAi } from '@/hooks/use-customer-ai';

const SUGGESTIONS = [
  'Món chay không cay dưới 100k',
  'Bàn này đã gọi món gì rồi?',
  'Có món nào không đậu phộng không?',
];

/**
 * Nút trợ lý AI dạng nổi ở góc dưới phải trang gọi món QR.
 * Khách chat với AI để tìm món / hỏi về bàn mà không cần đăng nhập.
 */
export function CustomerAiChat({
  tableId,
  tableNumber,
}: {
  tableId: number;
  tableNumber: string;
}) {
  const [open, setOpen] = useState(false);
  const [input, setInput] = useState('');
  const { messages, streaming, loadingHistory, send, reset } = useCustomerAi(tableId, tableNumber);

  function submit(e: React.FormEvent) {
    e.preventDefault();
    const text = input.trim();
    if (!text || streaming) return;
    send(text);
    setInput('');
  }

  return (
    <>
      {/* Panel chat */}
      {open && (
        <div className="fixed bottom-24 right-4 z-50 flex h-[30rem] w-[calc(100vw-2rem)] max-w-sm flex-col overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-2xl">
          <div className="flex items-center justify-between border-b border-slate-100 bg-brand-600 px-4 py-3 text-white">
            <div className="flex items-center gap-2">
              <Sparkles className="h-4 w-4" />
              <div>
                <p className="text-sm font-semibold">Trợ lý AI</p>
                <p className="text-xs text-white/80">Bàn {tableNumber}</p>
              </div>
            </div>
            <div className="flex items-center gap-1">
              <button
                type="button"
                title="Xoá hội thoại"
                className="rounded-lg p-1.5 hover:bg-white/15"
                onClick={() => void reset()}
              >
                <RotateCcw className="h-4 w-4" />
              </button>
              <button
                type="button"
                title="Đóng"
                className="rounded-lg p-1.5 hover:bg-white/15"
                onClick={() => setOpen(false)}
              >
                <X className="h-4 w-4" />
              </button>
            </div>
          </div>

          <div className="scroll-slim flex-1 space-y-3 overflow-y-auto p-3">
            {loadingHistory ? (
              <div className="flex justify-center py-6">
                <Spinner />
              </div>
            ) : messages.length === 0 ? (
              <div className="flex h-full flex-col items-center justify-center text-center text-slate-400">
                <Bot className="mb-2 h-8 w-8" />
                <p className="px-4 text-sm">
                  Xin chào! Hỏi mình về thực đơn hoặc tình trạng gọi món của bàn nhé.
                </p>
                <div className="mt-4 flex flex-col gap-2 px-2">
                  {SUGGESTIONS.map((s) => (
                    <button
                      key={s}
                      type="button"
                      className="rounded-full border border-slate-200 px-3 py-1.5 text-xs text-slate-600 hover:border-brand-300 hover:bg-brand-50"
                      onClick={() => send(s)}
                    >
                      {s}
                    </button>
                  ))}
                </div>
              </div>
            ) : (
              messages.map((m, i) => (
                <div key={i} className={`flex ${m.role === 'USER' ? 'justify-end' : 'justify-start'}`}>
                  <div
                    className={`max-w-[85%] whitespace-pre-wrap rounded-2xl px-3 py-2 text-sm ${
                      m.role === 'USER' ? 'bg-brand-600 text-white' : 'bg-slate-100 text-slate-800'
                    }`}
                  >
                    {m.content || (streaming && i === messages.length - 1 ? '…' : '')}
                  </div>
                </div>
              ))
            )}
          </div>

          <form onSubmit={submit} className="flex items-center gap-2 border-t border-slate-100 p-3">
            <Input
              value={input}
              onChange={(e) => setInput(e.target.value)}
              placeholder="Nhập câu hỏi…"
              disabled={streaming}
            />
            <Button type="submit" loading={streaming} disabled={!input.trim()}>
              <Send className="h-4 w-4" />
            </Button>
          </form>
        </div>
      )}

      {/* Nút nổi (ẩn khi panel đang mở) */}
      {!open && (
        <button
          type="button"
          onClick={() => setOpen(true)}
          className="fixed bottom-24 right-4 z-50 flex h-14 w-14 items-center justify-center rounded-full bg-brand-600 text-white shadow-lg transition hover:bg-brand-700"
          title="Trợ lý AI"
          aria-label="Mở trợ lý AI"
        >
          <Bot className="h-6 w-6" />
        </button>
      )}
    </>
  );
}
