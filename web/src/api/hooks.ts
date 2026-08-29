import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  approveArtifact,
  editArtifact,
  fetchAgentMetrics,
  fetchAgentRuns,
  fetchJob,
  fetchJobs,
  fetchMarketIntel,
  fetchRecentRuns,
  rejectArtifact,
  transitionStage,
} from './client';
import type { Stage } from './types';

export const useJobs = (page = 0, size = 50) =>
  useQuery({ queryKey: ['jobs', page, size], queryFn: () => fetchJobs(page, size) });

export const useJob = (jobKey: string | undefined) =>
  useQuery({
    queryKey: ['job', jobKey],
    queryFn: () => fetchJob(jobKey!),
    enabled: !!jobKey,
  });

export const useRecentRuns = (limit = 50) =>
  useQuery({
    queryKey: ['recentRuns', limit],
    queryFn: () => fetchRecentRuns(limit),
    refetchInterval: 10_000,
  });

export const useAgentRuns = (jobKey: string | undefined) =>
  useQuery({
    queryKey: ['agentRuns', jobKey],
    queryFn: () => fetchAgentRuns(jobKey!),
    enabled: !!jobKey,
  });

export const useAgentMetrics = () =>
  useQuery({
    queryKey: ['agentMetrics'],
    queryFn: fetchAgentMetrics,
    refetchInterval: 10_000,
  });

export const useMarketIntel = () =>
  useQuery({
    queryKey: ['marketIntel'],
    queryFn: fetchMarketIntel,
    refetchInterval: 30_000,
  });

// Mutations invalidate the affected queries so the read model re-fetches after a human action.

export function useArtifactAction(jobKey: string | undefined) {
  const qc = useQueryClient();
  const invalidate = () => {
    qc.invalidateQueries({ queryKey: ['job', jobKey] });
    qc.invalidateQueries({ queryKey: ['jobs'] });
  };
  return {
    approve: useMutation({ mutationFn: (id: number) => approveArtifact(id), onSuccess: invalidate }),
    reject: useMutation({ mutationFn: (id: number) => rejectArtifact(id), onSuccess: invalidate }),
    edit: useMutation({
      mutationFn: (v: { id: number; content: string }) => editArtifact(v.id, v.content),
      onSuccess: invalidate,
    }),
  };
}

export function useStageTransition() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (v: { jobKey: string; stage: Stage }) => transitionStage(v.jobKey, v.stage),
    onSuccess: (_data, v) => {
      qc.invalidateQueries({ queryKey: ['jobs'] });
      qc.invalidateQueries({ queryKey: ['job', v.jobKey] });
    },
  });
}
