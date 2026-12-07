'use client';

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { apiDelete, apiGet, apiPost, apiPut } from '@/lib/api';
import type {
  Category,
  CategoryRequest,
  Combo,
  ComboRequest,
  Dish,
  DishRequest,
  Review,
  ReviewRequest,
  SyncEmbeddingResponse,
} from '@/types/domain';

export function useCategories() {
  return useQuery({
    queryKey: ['categories'],
    queryFn: () => apiGet<Category[]>('/api/categories'),
    retry: false,
  });
}

export function useDishes() {
  return useQuery({
    queryKey: ['dishes'],
    queryFn: () => apiGet<Dish[]>('/api/dishes'),
  });
}

export function useDish(id: string) {
  return useQuery({
    queryKey: ['dish', id],
    queryFn: () => apiGet<Dish>(`/api/dishes/${id}`),
    enabled: !!id,
  });
}

export function useCombos() {
  return useQuery({
    queryKey: ['combos'],
    queryFn: () => apiGet<Combo[]>('/api/combos'),
    retry: false,
  });
}

export function useReviews(dishId: string) {
  return useQuery({
    queryKey: ['reviews', dishId],
    queryFn: () => apiGet<Review[]>(`/api/dishes/${dishId}/reviews`),
    enabled: !!dishId,
  });
}

export function useCreateReview(dishId: string) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: ReviewRequest) => apiPost<Review>(`/api/dishes/${dishId}/reviews`, body),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['reviews', dishId] }),
  });
}

export function useRagSearch() {
  return useMutation({
    mutationFn: ({ query, allergies }: { query: string; allergies?: string[] }) =>
      apiGet<Dish[]>('/api/dishes/rag', {
        params: { query, allergies: allergies?.length ? allergies : undefined, limit: 12 },
      }),
  });
}

// ---------- Admin ----------
export function useCreateDish() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: DishRequest) => apiPost<Dish>('/api/dishes', body),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['dishes'] }),
  });
}

export function useUpdateDish(id: string) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: DishRequest) => apiPut<Dish>(`/api/dishes/${id}`, body),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['dishes'] }),
  });
}

export function useDeleteDish() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => apiDelete<null>(`/api/dishes/${id}`),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['dishes'] }),
  });
}

export function useSyncEmbedding() {
  return useMutation({
    mutationFn: () => apiPost<SyncEmbeddingResponse>('/api/dishes/sync-embedding'),
  });
}

export function useCreateCategory() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: CategoryRequest) => apiPost<Category>('/api/categories', body),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['categories'] }),
  });
}

export function useCreateCombo() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: ComboRequest) => apiPost<Combo>('/api/combos', body),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['combos'] }),
  });
}
