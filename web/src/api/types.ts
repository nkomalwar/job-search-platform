// Types mirror the tracker-service contract exactly (GraphQL schema + REST DTOs).
// Keep these in sync with tracker-service/src/main/resources/graphql/schema.graphqls and
// the web/dto/* records — the SPA has no codegen, so drift is a manual hazard.

export type Priority = 'HIGH' | 'MEDIUM' | 'LOW' | 'SKIP';

export type Stage =
  | 'DISCOVERED'
  | 'ANALYZED'
  | 'DRAFT_READY'
  | 'APPLIED'
  | 'INTERVIEW'
  | 'OFFER'
  | 'REJECTED';

export const STAGES: Stage[] = [
  'DISCOVERED',
  'ANALYZED',
  'DRAFT_READY',
  'APPLIED',
  'INTERVIEW',
  'OFFER',
  'REJECTED',
];

export type ArtifactStatus = 'DRAFT' | 'APPROVED' | 'REJECTED';
export type ArtifactKind = 'RESUME' | 'COVER_LETTER';

export interface Analysis {
  resumeFitScore: number;
  seniorityFitScore: number;
  relocationLikelihood: number;
  overallScore: number;
  priority: Priority;
  missingSkills: string[];
  rationale: string | null;
}

export interface Artifact {
  id: string;
  kind: ArtifactKind | string;
  version: number;
  content: string;
  status: ArtifactStatus | string;
  updatedAt: string;
}

// A recruiter / hiring-manager outreach lead from the Recruiter Intel agent.
// Human-in-the-loop: a suggestion to verify and act on, never auto-contacted.
export interface Contact {
  id: string;
  name: string;
  role: string | null;
  linkedinUrl: string | null;
  email: string | null;
  confidence: number;
  source: string | null;
}

export type OutreachChannel = 'LINKEDIN' | 'EMAIL';

// A drafted outreach message from the Networking agent.
// Human-in-the-loop: a draft to personalize and send yourself, never auto-sent.
export interface Outreach {
  id: string;
  contactName: string;
  channel: OutreachChannel | string;
  subject: string | null;
  body: string;
}

export interface Job {
  id: string;
  jobKey: string;
  company: string;
  title: string;
  location: string | null;
  absoluteUrl: string | null;
  description: string | null;
  discoveredAt: string;
  analysis: Analysis | null;
  stage: Stage;
  artifacts: Artifact[];
  contacts: Contact[];
  outreach: Outreach[];
}

export type AgentRunStatus = 'OK' | 'ERROR';

export interface AgentRun {
  id: string;
  jobKey: string;
  agent: string;
  phase: string;
  status: AgentRunStatus | string;
  latencyMillis: number;
  model: string | null;
  promptTokens: number | null;
  completionTokens: number | null;
  totalTokens: number;
  detail: string | null;
  occurredAt: string;
}

export interface AgentMetrics {
  agent: string;
  runs: number;
  promptTokens: number;
  completionTokens: number;
  totalTokens: number;
  totalLatencyMillis: number;
  avgLatencyMillis: number;
  errors: number;
}

// Market Intel — the analytics rollup from the Market Intel agent (candidate-agnostic).
// Mirrors the MarketIntel GraphQL type / MarketIntelView DTO.
export interface TechDemand {
  technology: string;
  count: number;
}

export interface Count {
  label: string;
  count: number;
}

export interface CompensationStats {
  postingsWithComp: number;
  minAnnual: number | null;
  maxAnnual: number | null;
  avgMinAnnual: number | null;
  avgMaxAnnual: number | null;
  currency: string | null;
}

export interface MarketIntel {
  totalPostings: number;
  topTechnologies: TechDemand[];
  seniorityDistribution: Count[];
  remoteDistribution: Count[];
  hiringByCompany: Count[];
  compensation: CompensationStats;
}

// REST mutation responses
export interface ArtifactResponse {
  id: number;
  jobId: number | null;
  kind: string;
  version: number;
  content: string;
  status: string;
  updatedAt: string;
}

export interface StageResponse {
  id: number;
  jobKey: string;
  stage: Stage;
  updatedAt: string;
}
