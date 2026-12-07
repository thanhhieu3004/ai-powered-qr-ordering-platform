'use client';

import { getToken } from './token';

export interface SseOptions {
  method?: 'GET' | 'POST';
  body?: unknown;
  signal?: AbortSignal;
  onEvent?: (event: string, data: string) => void;
  onMessage?: (data: string) => void;
  onError?: (error: unknown) => void;
  onClose?: () => void;
}

/**
 * Mở SSE qua fetch (khác EventSource: gửi được Authorization header + POST).
 * Trả về khi stream đóng hoặc bị abort.
 */
export async function openSse(url: string, options: SseOptions = {}): Promise<void> {
  const headers: Record<string, string> = { Accept: 'text/event-stream' };
  const token = getToken();
  if (token) headers.Authorization = `Bearer ${token}`;

  let body: string | undefined;
  if (options.body !== undefined) {
    headers['Content-Type'] = 'application/json';
    body = JSON.stringify(options.body);
  }

  try {
    const res = await fetch(url, {
      method: options.method ?? 'GET',
      headers,
      body,
      signal: options.signal,
    });
    if (!res.ok || !res.body) {
      throw new Error(`SSE kết nối thất bại (HTTP ${res.status})`);
    }

    const reader = res.body.getReader();
    const decoder = new TextDecoder();
    let buffer = '';
    let eventName = 'message';
    let dataLines: string[] = [];

    for (;;) {
      const { value, done } = await reader.read();
      if (done) break;
      buffer += decoder.decode(value, { stream: true });

      let newlineIndex: number;
      while ((newlineIndex = buffer.indexOf('\n')) >= 0) {
        let line = buffer.slice(0, newlineIndex);
        buffer = buffer.slice(newlineIndex + 1);
        if (line.endsWith('\r')) line = line.slice(0, -1);

        if (line === '') {
          if (dataLines.length > 0) {
            const data = dataLines.join('\n');
            options.onEvent?.(eventName, data);
            options.onMessage?.(data);
          }
          eventName = 'message';
          dataLines = [];
          continue;
        }
        if (line.startsWith(':')) continue;

        const colon = line.indexOf(':');
        const field = colon === -1 ? line : line.slice(0, colon);
        let value2 = colon === -1 ? '' : line.slice(colon + 1);
        if (value2.startsWith(' ')) value2 = value2.slice(1);

        if (field === 'event') eventName = value2;
        else if (field === 'data') dataLines.push(value2);
      }
    }
    options.onClose?.();
  } catch (error) {
    if ((error as { name?: string })?.name === 'AbortError') {
      options.onClose?.();
      return;
    }
    options.onError?.(error);
  }
}
