'use client';

import { useCallback, useEffect, useRef, useState } from 'react';
import { toast } from 'sonner';
import { apiDelete, apiGet, apiUrl } from '@/lib/api';
import { openSse } from '@/lib/sse';
import type { CustomerChatRequest, MessageView } from '@/types/domain';

/** Khoá hội thoại riêng của khách vãng lai (chưa quét QR), giữ ở trình duyệt. */
const GUEST_SESSION_KEY = 'qro.ai.guest_session';

function getOrCreateGuestSessionId(): string {
  try {
    const existing = window.localStorage.getItem(GUEST_SESSION_KEY);
    if (existing) return existing;
    const created =
      typeof crypto !== 'undefined' && 'randomUUID' in crypto
        ? crypto.randomUUID()
        : `guest-${Date.now()}-${Math.random().toString(16).slice(2)}`;
    window.localStorage.setItem(GUEST_SESSION_KEY, created);
    return created;
  } catch {
    return `guest-${Date.now()}-${Math.random().toString(16).slice(2)}`;
  }
}

function rememberGuestSessionId(sessionId: string) {
  try {
    window.localStorage.setItem(GUEST_SESSION_KEY, sessionId);
  } catch {
    /* bỏ qua — vẫn dùng được trong phiên hiện tại */
  }
}

/**
 * Trợ lý AI công khai cho mọi khách trên website (không cần đăng nhập).
 *
 * <p>Hai chế độ khoá hội thoại ở backend:</p>
 * <ul>
 *   <li>Đã quét QR ({@code tableId != null}): hội thoại dùng chung theo bàn
 *       {@code table:{tableId}}, lịch sử tải theo bàn.</li>
 *   <li>Khách vãng lai ({@code tableId == null}): hội thoại riêng theo {@code guest:{sessionId}},
 *       {@code sessionId} do trình duyệt tự sinh và giữ ở localStorage để nhớ lịch sử.</li>
 * </ul>
 *
 * <p>Backend chỉ cho phép các tool đọc dữ liệu ở cả hai chế độ.</p>
 */
export function useCustomerAi(tableId: number | null, tableNumber?: string | null) {
  const [messages, setMessages] = useState<MessageView[]>([]);
  const [streaming, setStreaming] = useState(false);
  const [loadingHistory, setLoadingHistory] = useState(false);
  const abortRef = useRef<AbortController | null>(null);

  // Chỉ cấp sessionId khách vãng lai khi chưa có bàn.
  const [guestSessionId, setGuestSessionId] = useState<string | null>(null);
  useEffect(() => {
    if (tableId == null && !guestSessionId) {
      setGuestSessionId(getOrCreateGuestSessionId());
    }
  }, [tableId, guestSessionId]);

  const conversationKey =
    tableId != null ? `table:${tableId}` : guestSessionId ? `guest:${guestSessionId}` : null;

  useEffect(() => {
    if (!conversationKey) return;
    let active = true;
    setMessages([]);
    setLoadingHistory(true);
    const url =
      tableId != null
        ? `/api/ai/public/sessions/${tableId}/history`
        : `/api/ai/public/sessions/history?sessionId=${encodeURIComponent(guestSessionId ?? '')}`;
    apiGet<MessageView[]>(url)
      .then((history) => {
        if (active) setMessages(history);
      })
      .catch(() => {
        /* chưa có hội thoại nào — bỏ qua */
      })
      .finally(() => {
        if (active) setLoadingHistory(false);
      });
    return () => {
      active = false;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [conversationKey]);

  const send = useCallback(
    (text: string) => {
      const value = text.trim();
      if (!value || streaming) return;
      if (tableId == null && !guestSessionId) return;

      setMessages((prev) => [
        ...prev,
        { role: 'USER', content: value },
        { role: 'ASSISTANT', content: '' },
      ]);
      setStreaming(true);

      const controller = new AbortController();
      abortRef.current = controller;
      const body: CustomerChatRequest =
        tableId != null
          ? { tableId, tableNumber, message: value }
          : { sessionId: guestSessionId, message: value };

      void openSse(apiUrl('/api/ai/public/chat/stream'), {
        method: 'POST',
        body,
        signal: controller.signal,
        onEvent: (event, data) => {
          if (event === 'session' && tableId == null && data.startsWith('guest:')) {
            // Backend cấp lại sessionId khi client chưa gửi: ghi nhớ để các tin sau nối tiếp hội thoại.
            const adopted = data.slice('guest:'.length);
            if (adopted && adopted !== guestSessionId) {
              rememberGuestSessionId(adopted);
              setGuestSessionId(adopted);
            }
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
            toast.error(data || 'Trợ lý AI gặp lỗi');
          }
        },
        onError: (err) =>
          toast.error(err instanceof Error ? err.message : 'Kết nối trợ lý AI thất bại'),
        onClose: () => setStreaming(false),
      });
    },
    [streaming, tableId, tableNumber, guestSessionId],
  );

  const reset = useCallback(async () => {
    try {
      if (tableId != null) {
        await apiDelete<null>(`/api/ai/public/sessions/${tableId}`);
      } else if (guestSessionId) {
        await apiDelete<null>('/api/ai/public/sessions', { params: { sessionId: guestSessionId } });
      }
    } catch {
      /* không quan trọng — chỉ xoá lịch sử hiển thị */
    }
    setMessages([]);
  }, [tableId, guestSessionId]);

  return { messages, streaming, loadingHistory, send, reset, isGuest: tableId == null };
}
