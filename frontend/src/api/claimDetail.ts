import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { claimKeys } from './claims';
import { API_BASE, getJson, sendForm, sendJson } from './client';
import type {
  ClaimDetail, ClaimDocument, ClaimEvent, EstimateUpdateRequest, QueueMessageRequest, RepairerMessage,
  StatusChangeRequest,
} from './types';

/** While a message is still PENDING, its delivery status is checked this often. */
const PENDING_MESSAGE_REFRESH_MS = 3_000;

export function useClaim(id: number, enabled = true) {
  return useQuery({
    queryKey: claimKeys.detail(id),
    queryFn: ({ signal }) => getJson<ClaimDetail>(`/claims/${id}`, signal),
    enabled,
  });
}

export function useClaimEvents(id: number) {
  return useQuery({
    queryKey: claimKeys.events(id),
    queryFn: ({ signal }) => getJson<ClaimEvent[]>(`/claims/${id}/events`, signal),
  });
}

export function useClaimDocuments(id: number) {
  return useQuery({
    queryKey: claimKeys.documents(id),
    queryFn: ({ signal }) => getJson<ClaimDocument[]>(`/claims/${id}/documents`, signal),
  });
}

export function useClaimMessages(id: number) {
  return useQuery({
    queryKey: claimKeys.messages(id),
    queryFn: ({ signal }) => getJson<RepairerMessage[]>(`/claims/${id}/messages`, signal),
    refetchInterval: (query) =>
      query.state.data?.some((message) => message.status === 'PENDING') ? PENDING_MESSAGE_REFRESH_MS : false,
  });
}

export function documentContentUrl(documentId: number): string {
  return `${API_BASE}/documents/${documentId}/content`;
}

/** After any change: the claim, its timeline, documents and messages, the caseload and the summary. */
function useRefreshClaims() {
  const queryClient = useQueryClient();
  return () => queryClient.invalidateQueries({ queryKey: claimKeys.all });
}

export function useChangeStatus(id: number) {
  const queryClient = useQueryClient();
  const refresh = useRefreshClaims();
  return useMutation({
    mutationFn: (change: StatusChangeRequest) =>
      sendJson<ClaimDetail>('POST', `/claims/${id}/status-transitions`, change),
    onSuccess: (claim) => {
      queryClient.setQueryData(claimKeys.detail(id), claim);
      return refresh();
    },
  });
}

export function useUpdateEstimate(id: number) {
  const queryClient = useQueryClient();
  const refresh = useRefreshClaims();
  return useMutation({
    mutationFn: (change: EstimateUpdateRequest) => sendJson<ClaimDetail>('PATCH', `/claims/${id}/estimate`, change),
    onSuccess: (claim) => {
      queryClient.setQueryData(claimKeys.detail(id), claim);
      return refresh();
    },
  });
}

export function useUploadDocument(id: number) {
  const refresh = useRefreshClaims();
  return useMutation({
    mutationFn: (file: File) => {
      const form = new FormData();
      form.append('file', file);
      return sendForm<ClaimDocument>(`/claims/${id}/documents`, form);
    },
    onSuccess: () => refresh(),
  });
}

export function useQueueMessage(id: number) {
  const refresh = useRefreshClaims();
  return useMutation({
    mutationFn: (message: QueueMessageRequest) =>
      sendJson<RepairerMessage>('POST', `/claims/${id}/messages`, message),
    onSuccess: () => refresh(),
  });
}

export function useRetryMessage() {
  const refresh = useRefreshClaims();
  return useMutation({
    mutationFn: (messageId: number) => sendJson<RepairerMessage>('POST', `/messages/${messageId}/retry`),
    onSuccess: () => refresh(),
  });
}
