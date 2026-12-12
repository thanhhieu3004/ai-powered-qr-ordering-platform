'use client';

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { apiDelete, apiGet, apiPost } from '@/lib/api';
import type { AiStatus, MessageView, SessionResponse } from '@/types/domain';

export function useAiStatus() {
  return useQuery({
    queryKey: ['ai', 'status'],
    queryFn: () => apiGet<AiStatus>('/api/ai/status'),
    retry: false,
  });
}

export function useAiSessions() {
  return useQuery({
    queryKey: ['ai', 'sessions'],
    queryFn: () => apiGet<string[]>('/api/ai/sessions'),
  });
}

export function useCreateSession() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: () => apiPost<SessionResponse>('/api/ai/sessions'),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['ai', 'sessions'] }),
  });
}

export function useHistory(sessionId: string | null) {
  return useQuery({
    queryKey: ['ai', 'history', sessionId],
    queryFn: () => apiGet<MessageView[]>(`/api/ai/sessions/${sessionId}/history`),
    enabled: !!sessionId,
  });
}

export function useDeleteSession() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => apiDelete<null>(`/api/ai/sessions/${id}`),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['ai', 'sessions'] }),
  });
}
