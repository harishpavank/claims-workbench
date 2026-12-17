import { QueryClient } from '@tanstack/react-query';
import { shouldRetryRead } from './client';

export function createQueryClient() {
  return new QueryClient({
    defaultOptions: {
      queries: { retry: shouldRetryRead, staleTime: 30_000 },
      // Changes are never retried automatically (DESIGN.md section 6).
      mutations: { retry: false },
    },
  });
}
