'use client';

import { useEffect, useRef, useState } from 'react';
import { Bot, Plus, RotateCcw, Send, Sparkles, Trash2 } from 'lucide-react';
import { toast } from 'sonner';
import { useQueryClient } from '@tanstack/react-query';
import { RequireAuth } from '@/components/require-auth';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/field';
import { Badge, PageHeader, Spinner } from '@/components/ui/misc';
import {
  useAiSessions,
  useAiStatus,
  useCreateSession,
  useDeleteSession,
  useHistory,
} from '@/hooks/use-ai';
import { useCustomerAi } from '@/hooks/use-customer-ai';
import { useAuth } from '@/providers/auth-provider';
import { apiUrl } from '@/lib/api';
import { openSse } from '@/lib/sse';
import type { MessageView } from '@/types/domain';

function AiContent() {
  const qc = useQueryClient();
  const sessions = useAiSessions();
  const createSession = useCreateSession();
  const deleteSession = useDeleteSession();
  const status = useAiStatus();
  const [sessionId, setSessionId] = useState<string | null>(null);
  const history = useHistory(sessionId);

  const [messages, setMessages] = useState<MessageView[]>([]);
  const [input, setInput] = useState('');
  const [streaming, setStreaming] = useState(false);
  const abortRef = useRef<AbortController | null>(null);

  useEffect(() => {
    if (history.data) setMessages(history.data);
  }, [history.data]);

  // Tự tạo session khi chưa có.
  useEffect(() => {
    if (!sessionId && (sessions.data ?? []).length > 0) {
      setSessionId(sessions.data![0]);
    }
  }, [sessions.data, sessionId]);

  function newSession() {
    createSession.mutate(undefined, {
      onSuccess: (r) => {
        setSessionId(r.sessionId);
        setMessages([]);
        toast.success(`Session mới: ${r.sessionId.slice(0, 8)}…`);
      },
      onError: (err) => toast.error(err instanceof Error ? err.message : 'Tạo session thất bại'),
    });
  }

  function send(e: React.FormEvent) {
    e.preventDefault();
    const text = input.trim();
    if (!text || streaming) return;

    setMessages((prev) => [...prev, { role: 'USER', content: text }, { role: 'ASSISTANT', content: '' }]);
    setInput('');
    setStreaming(true);

    const controller = new AbortController();
    abortRef.current = controller;

    void openSse(apiUrl('/api/ai/chat/stream'), {
      method: 'POST',
      body: { sessionId, message: text },
      signal: controller.signal,
      onEvent: (event, data) => {
        if (event === 'session') {
          setSessionId(data);
        } else if (event === 'token') {
          setMessages((prev) => {
            const copy = [...prev];
            const last = copy[copy.length - 1];
            if (last && last.role === 'ASSISTANT') {
              copy[copy.length - 1] = { ...last, content: last.content + data };
            }
            return copy;
          });
        } else if (event === 'error') {
          toast.error(data || 'AI gặp lỗi');
        } else if (event === 'done') {
          void qc.invalidateQueries({ queryKey: ['ai', 'sessions'] });
        }
      },
      onError: (err) => toast.error(err instanceof Error ? err.message : 'Kết nối AI thất bại'),
      onClose: () => setStreaming(false),
    });
  }

  return (
    <div>
      <PageHeader
        title="Trợ lý AI"
        description="Chat streaming (SSE) với tool-calling qua MCP server."
        actions={
          <div className="flex items-center gap-2">
            {status.data && (
              <>
                <Badge className={status.data.demo ? 'bg-amber-100 text-amber-700' : 'bg-emerald-100 text-emerald-700'}>
                  {status.data.demo ? 'Demo mode' : 'LLM thật'}
                </Badge>
                <Badge className={status.data.toolCalling ? 'bg-blue-100 text-blue-700' : 'bg-slate-100 text-slate-600'}>
                  {status.data.toolCalling ? 'Tool calling' : 'Không tool'}
                </Badge>
              </>
            )}
            <Button size="sm" variant="outline" loading={createSession.isPending} onClick={newSession}>
              <Plus className="h-4 w-4" /> Session mới
            </Button>
          </div>
        }
      />

      <div className="grid gap-6 lg:grid-cols-[260px_1fr]">
        <Card className="h-fit">
          <CardHeader>
            <CardTitle className="text-sm">Phiên chat</CardTitle>
          </CardHeader>
          <CardContent className="space-y-1">
            {sessions.isLoading ? (
              <Spinner />
            ) : (sessions.data ?? []).length === 0 ? (
              <p className="text-sm text-slate-400">Chưa có phiên nào.</p>
            ) : (
              sessions.data!.map((id) => (
                <div
                  key={id}
                  className={`flex items-center justify-between rounded-lg px-2 py-1.5 text-sm ${
                    sessionId === id ? 'bg-brand-50 text-brand-700' : 'hover:bg-slate-100'
                  }`}
                >
                  <button className="flex-1 truncate text-left font-mono text-xs" onClick={() => setSessionId(id)}>
                    {id}
                  </button>
                  <button
                    onClick={() =>
                      deleteSession.mutate(id, {
                        onSuccess: () => {
                          if (sessionId === id) {
                            setSessionId(null);
                            setMessages([]);
                          }
                          toast.success('Đã xoá phiên');
                        },
                      })
                    }
                  >
                    <Trash2 className="h-3.5 w-3.5 text-slate-400 hover:text-rose-500" />
                  </button>
                </div>
              ))
            )}
          </CardContent>
        </Card>

        <Card className="flex h-[70vh] flex-col">
          <CardContent className="flex flex-1 flex-col overflow-hidden p-0">
            <div className="scroll-slim flex-1 space-y-4 overflow-y-auto p-4">
              {messages.length === 0 && (
                <div className="flex h-full flex-col items-center justify-center text-center text-slate-400">
                  <Sparkles className="mb-2 h-8 w-8" />
                  <p className="text-sm">Hỏi AI: “Tìm món chay không cay”, “Món nào ít dị ứng hải sản?”.</p>
                </div>
              )}
              {messages.map((m, i) => (
                <div
                  key={i}
                  className={`flex ${m.role === 'USER' ? 'justify-end' : 'justify-start'}`}
                >
                  <div
                    className={`max-w-[80%] whitespace-pre-wrap rounded-2xl px-4 py-2 text-sm ${
                      m.role === 'USER'
                        ? 'bg-brand-600 text-white'
                        : 'bg-slate-100 text-slate-800'
                    }`}
                  >
                    {m.content || (streaming && i === messages.length - 1 ? '…' : '')}
                  </div>
                </div>
              ))}
            </div>
            <form onSubmit={send} className="flex items-center gap-2 border-t border-slate-100 p-3">
              <Input
                value={input}
                onChange={(e) => setInput(e.target.value)}
                placeholder="Nhập tin nhắn…"
                disabled={streaming}
              />
              <Button type="submit" loading={streaming} disabled={!input.trim()}>
                <Send className="h-4 w-4" />
              </Button>
            </form>
          </CardContent>
        </Card>
      </div>
    </div>
  );
}

const GUEST_SUGGESTIONS = [
  'Món chay không cay dưới 100k',
  'Có món nào không đậu phộng không?',
  'Món nào ngon, đáng thử?',
];

/**
 * Trợ lý AI cho khách chưa đăng nhập (khách vãng lai): dùng endpoint công khai chỉ-đọc
 * qua {@link useCustomerAi} với hội thoại riêng theo trình duyệt, không cần tài khoản.
 */
function GuestAiContent() {
  const { messages, streaming, loadingHistory, send, reset } = useCustomerAi(null);
  const [input, setInput] = useState('');

  function submit(e: React.FormEvent) {
    e.preventDefault();
    const text = input.trim();
    if (!text || streaming) return;
    send(text);
    setInput('');
  }

  return (
    <div>
      <PageHeader
        title="Trợ lý AI"
        description="Hỏi về thực đơn, món ăn và dị ứng — không cần đăng nhập. Muốn gọi món cho bàn của bạn, hãy quét QR trên bàn."
        actions={
          <Button size="sm" variant="outline" onClick={() => void reset()}>
            <RotateCcw className="h-4 w-4" /> Hội thoại mới
          </Button>
        }
      />

      <Card className="flex h-[70vh] flex-col">
        <CardContent className="flex flex-1 flex-col overflow-hidden p-0">
          <div className="scroll-slim flex-1 space-y-4 overflow-y-auto p-4">
            {loadingHistory ? (
              <div className="flex justify-center py-6">
                <Spinner />
              </div>
            ) : messages.length === 0 ? (
              <div className="flex h-full flex-col items-center justify-center text-center text-slate-400">
                <Bot className="mb-2 h-8 w-8" />
                <p className="text-sm">
                  Xin chào! Hỏi mình về thực đơn, món ăn hay dị ứng nhé. Muốn gọi món thì quét QR trên bàn để chọn bàn.
                </p>
                <div className="mt-4 flex flex-wrap justify-center gap-2 px-2">
                  {GUEST_SUGGESTIONS.map((s) => (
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
                <div
                  key={i}
                  className={`flex ${m.role === 'USER' ? 'justify-end' : 'justify-start'}`}
                >
                  <div
                    className={`max-w-[80%] whitespace-pre-wrap rounded-2xl px-4 py-2 text-sm ${
                      m.role === 'USER'
                        ? 'bg-brand-600 text-white'
                        : 'bg-slate-100 text-slate-800'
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
              placeholder="Nhập tin nhắn…"
              disabled={streaming}
            />
            <Button type="submit" loading={streaming} disabled={!input.trim()}>
              <Send className="h-4 w-4" />
            </Button>
          </form>
        </CardContent>
      </Card>
    </div>
  );
}

export default function AiPage() {
  const { user, loading } = useAuth();

  if (loading) {
    return (
      <div className="flex justify-center py-20">
        <Spinner className="h-8 w-8" />
      </div>
    );
  }

  // Khách chưa đăng nhập: trợ lý AI công khai (chỉ-đọc). Nhân viên: bản đầy đủ như cũ.
  if (!user) {
    return <GuestAiContent />;
  }

  return (
    <RequireAuth>
      <AiContent />
    </RequireAuth>
  );
}
