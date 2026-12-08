'use client';

import { useCallback, useEffect, useRef, useState } from 'react';
import { toast } from 'sonner';
import { apiDelete, apiGet, apiUrl } from '@/lib/api';
import { openSse } from '@/lib/sse';
import type { CustomerChatRequest, MessageView } from '@/types/domain';

/**
 * Trợ lý AI công khai cho khách quét QR tại bàn.
 *
 * <p>Không cần đăng nhập: backend khoá hội thoại theo {@code table:{tableId}} và chỉ
 * cho phép các tool đọc dữ liệu. Lịch sử được tải lại khi mở trang.</p>
 */
export function useCustomerAi(tableId: number | null, tableNumber?: string | null) {
  const [messages, setMessages] = useState<MessageView[]>([]);
  const [streaming, setStreaming] = useState(false);
  const [loadingHistory, setLoadingHistory] = useState(false);
  const abortRef = useRef<AbortController | null>(null);

  useEffect(() => {
    if (tableId == null) return;
    let active = true;
    setLoadingHistory(true);
    apiGet<MessageView[]>(`/api/ai/public/sessions/${tableId}/history`)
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
  }, [tableId]);

  const send = useCallback(
    (text: string) => {
      const value = text.trim();
      if (!value || streaming || tableId == null) return;

      setMessages((prev) => [
        ...prev,
        { role: 'USER', content: value },
        { role: 'ASSISTANT', content: '' },
      ]);
      setStreaming(true);

      const controller = new AbortController();
      abortRef.current = controller;
      const body: CustomerChatRequest = { tableId, tableNumber, message: value };

      void openSse(apiUrl('/api/ai/public/chat/stream'), {
        method: 'POST',
        body,
        signal: controller.signal,
        onEvent: (event, data) => {
          if (event === 'token') {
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
    [streaming, tableId, tableNumber],
  );

  const reset = useCallback(async () => {
    if (tableId == null) return;
    try {
      await apiDelete<null>(`/api/ai/public/sessions/${tableId}`);
    } catch {
      /* không quan trọng — chỉ xoá lịch sử hiển thị */
    }
    setMessages([]);
  }, [tableId]);

  return { messages, streaming, loadingHistory, send, reset };
}
