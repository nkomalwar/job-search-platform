import { GraphQLClient } from 'graphql-request';
import type {
  AgentMetrics,
  AgentRun,
  ArtifactResponse,
  Job,
  MarketIntel,
  Stage,
  StageResponse,
} from './types';

// Same-origin: the Vite dev proxy forwards /graphql and /api to tracker-service (8084).
// graphql-request v7 requires an absolute URL (it constructs `new URL(endpoint)` with no base),
// so resolve `/graphql` against the current origin — still same-origin, still proxied.
export const gql = new GraphQLClient(new URL('/graphql', window.location.origin).toString());

// --- GraphQL reads ---

const JOB_FIELDS = `
  id jobKey company title location absoluteUrl description discoveredAt stage
  analysis {
    resumeFitScore seniorityFitScore relocationLikelihood overallScore
    priority missingSkills rationale
  }
  artifacts { id kind version content status updatedAt }
  contacts { id name role linkedinUrl email confidence source }
  outreach { id contactName channel subject body }
`;

export async function fetchJobs(page = 0, size = 50): Promise<Job[]> {
  const data = await gql.request<{ jobs: Job[] }>(
    `query Jobs($page: Int!, $size: Int!) { jobs(page: $page, size: $size) { ${JOB_FIELDS} } }`,
    { page, size },
  );
  return data.jobs;
}

export async function fetchJob(jobKey: string): Promise<Job | null> {
  const data = await gql.request<{ job: Job | null }>(
    `query Job($jobKey: String!) { job(jobKey: $jobKey) { ${JOB_FIELDS} } }`,
    { jobKey },
  );
  return data.job;
}

const AGENT_RUN_FIELDS = `
  id jobKey agent phase status latencyMillis model
  promptTokens completionTokens totalTokens detail occurredAt
`;

export async function fetchRecentRuns(limit = 50): Promise<AgentRun[]> {
  const data = await gql.request<{ recentRuns: AgentRun[] }>(
    `query RecentRuns($limit: Int!) { recentRuns(limit: $limit) { ${AGENT_RUN_FIELDS} } }`,
    { limit },
  );
  return data.recentRuns;
}

export async function fetchAgentRuns(jobKey: string): Promise<AgentRun[]> {
  const data = await gql.request<{ agentRuns: AgentRun[] }>(
    `query AgentRuns($jobKey: String!) { agentRuns(jobKey: $jobKey) { ${AGENT_RUN_FIELDS} } }`,
    { jobKey },
  );
  return data.agentRuns;
}

export async function fetchAgentMetrics(): Promise<AgentMetrics[]> {
  const data = await gql.request<{ agentMetrics: AgentMetrics[] }>(
    `query AgentMetrics {
      agentMetrics {
        agent runs promptTokens completionTokens totalTokens
        totalLatencyMillis avgLatencyMillis errors
      }
    }`,
  );
  return data.agentMetrics;
}

export async function fetchMarketIntel(): Promise<MarketIntel> {
  const data = await gql.request<{ marketIntel: MarketIntel }>(
    `query MarketIntel {
      marketIntel {
        totalPostings
        topTechnologies { technology count }
        seniorityDistribution { label count }
        remoteDistribution { label count }
        hiringByCompany { label count }
        compensation {
          postingsWithComp minAnnual maxAnnual avgMinAnnual avgMaxAnnual currency
        }
      }
    }`,
  );
  return data.marketIntel;
}

// --- REST mutations (side-effecting human actions) ---

async function post<T>(path: string, body?: unknown): Promise<T> {
  const res = await fetch(path, {
    method: 'POST',
    headers: body ? { 'Content-Type': 'application/json' } : {},
    body: body ? JSON.stringify(body) : undefined,
  });
  if (!res.ok) {
    const text = await res.text().catch(() => '');
    throw new Error(`${res.status} ${res.statusText}${text ? `: ${text}` : ''}`);
  }
  return res.json() as Promise<T>;
}

export const approveArtifact = (id: string | number) =>
  post<ArtifactResponse>(`/api/artifacts/${id}/approve`);

export const rejectArtifact = (id: string | number) =>
  post<ArtifactResponse>(`/api/artifacts/${id}/reject`);

export const editArtifact = (id: string | number, content: string) =>
  post<ArtifactResponse>(`/api/artifacts/${id}/edit`, { content });

export const transitionStage = (jobKey: string, stage: Stage) =>
  post<StageResponse>(`/api/jobs/${encodeURIComponent(jobKey)}/stage`, { stage });
