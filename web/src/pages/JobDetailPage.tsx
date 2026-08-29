import { useEffect, useState } from 'react';
import { Link as RouterLink, useParams } from 'react-router-dom';
import Markdown from 'react-markdown';
import {
  Alert,
  Box,
  Breadcrumbs,
  Button,
  Card,
  CardContent,
  Chip,
  Divider,
  Grid2 as Grid,
  Link,
  Stack,
  Tab,
  Tabs,
  TextField,
  Typography,
} from '@mui/material';
import { useAgentRuns, useArtifactAction, useJob } from '../api/hooks';
import type { Artifact, Contact, Outreach } from '../api/types';
import QueryState from '../ui/QueryState';
import AnalysisPanel from '../ui/AnalysisPanel';
import AgentTimeline from '../ui/AgentTimeline';
import { prettyStage, stageColor } from '../ui/format';

function ArtifactReview({ artifact, jobKey }: { artifact: Artifact; jobKey: string }) {
  const actions = useArtifactAction(jobKey);
  const [editing, setEditing] = useState(false);
  const [draft, setDraft] = useState(artifact.content);

  // Reset the local editor buffer whenever the persisted artifact changes (e.g. after save).
  useEffect(() => {
    setDraft(artifact.content);
    setEditing(false);
  }, [artifact.content, artifact.version]);

  const id = Number(artifact.id);
  const isDraft = artifact.status === 'DRAFT';
  const busy = actions.approve.isPending || actions.reject.isPending || actions.edit.isPending;

  return (
    <Box>
      <Stack direction="row" alignItems="center" spacing={1} sx={{ mb: 1.5 }}>
        <Chip
          label={artifact.status}
          size="small"
          color={artifact.status === 'APPROVED' ? 'success' : artifact.status === 'REJECTED' ? 'error' : 'warning'}
        />
        <Typography variant="caption" color="text.secondary">
          v{artifact.version}
        </Typography>
        <Box sx={{ flexGrow: 1 }} />
        {isDraft && !editing && (
          <>
            <Button size="small" onClick={() => setEditing(true)} disabled={busy}>
              Edit
            </Button>
            <Button
              size="small"
              color="error"
              onClick={() => actions.reject.mutate(id)}
              disabled={busy}
            >
              Reject
            </Button>
            <Button
              size="small"
              variant="contained"
              color="success"
              onClick={() => actions.approve.mutate(id)}
              disabled={busy}
            >
              Approve
            </Button>
          </>
        )}
        {editing && (
          <>
            <Button size="small" onClick={() => { setDraft(artifact.content); setEditing(false); }}>
              Cancel
            </Button>
            <Button
              size="small"
              variant="contained"
              onClick={() => actions.edit.mutate({ id, content: draft })}
              disabled={busy || draft === artifact.content}
            >
              Save edits
            </Button>
          </>
        )}
      </Stack>

      {actions.edit.isError && <Alert severity="error" sx={{ mb: 1 }}>Save failed.</Alert>}

      {editing ? (
        <TextField
          multiline
          fullWidth
          minRows={16}
          value={draft}
          onChange={(e) => setDraft(e.target.value)}
          slotProps={{ input: { sx: { fontFamily: 'monospace', fontSize: 13 } } }}
        />
      ) : (
        <Box sx={{ '& h1,& h2,& h3': { mt: 2 }, '& p': { my: 1 } }}>
          <Markdown>{artifact.content}</Markdown>
        </Box>
      )}
    </Box>
  );
}

function contactConfidenceColor(c: number): 'success' | 'warning' | 'default' {
  if (c >= 70) return 'success';
  if (c >= 45) return 'warning';
  return 'default';
}

/**
 * Recruiter / hiring-manager leads from the Recruiter Intel agent, strongest first.
 * Human-in-the-loop: each is a suggestion to verify and act on — the LinkedIn link is a
 * search to start from, never an auto-contacted profile.
 */
function ContactsCard({ contacts }: { contacts: Contact[] }) {
  return (
    <Card variant="outlined">
      <CardContent>
        <Typography variant="h6" sx={{ mb: 1.5 }}>
          Recruiter leads
        </Typography>
        {contacts.length === 0 ? (
          <Typography color="text.secondary">No leads suggested yet.</Typography>
        ) : (
          <Stack spacing={2} divider={<Divider flexItem />}>
            {contacts.map((c) => (
              <Box key={c.id}>
                <Stack direction="row" alignItems="center" spacing={1}>
                  <Typography variant="subtitle2" sx={{ flexGrow: 1 }}>
                    {c.name}
                  </Typography>
                  <Chip
                    label={`${c.confidence}%`}
                    size="small"
                    color={contactConfidenceColor(c.confidence)}
                  />
                </Stack>
                {c.role && (
                  <Typography variant="body2" color="text.secondary">
                    {c.role}
                  </Typography>
                )}
                <Stack direction="row" spacing={2} sx={{ mt: 0.5 }}>
                  {c.linkedinUrl && (
                    <Link href={c.linkedinUrl} target="_blank" rel="noreferrer" variant="caption">
                      LinkedIn search
                    </Link>
                  )}
                  {c.email && (
                    <Link href={`mailto:${c.email}`} variant="caption">
                      {c.email}
                    </Link>
                  )}
                </Stack>
                {c.source && (
                  <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mt: 0.5 }}>
                    {c.source}
                  </Typography>
                )}
              </Box>
            ))}
          </Stack>
        )}
      </CardContent>
    </Card>
  );
}

/**
 * Outreach message drafts from the Networking agent. Human-in-the-loop: each is a draft to
 * personalize and send yourself — nothing is auto-sent. A "Copy" button lifts the text out.
 */
function OutreachCard({ outreach }: { outreach: Outreach[] }) {
  const copy = (o: Outreach) => {
    const text = o.subject ? `Subject: ${o.subject}\n\n${o.body}` : o.body;
    void navigator.clipboard?.writeText(text);
  };

  return (
    <Card variant="outlined">
      <CardContent>
        <Typography variant="h6" sx={{ mb: 1.5 }}>
          Outreach drafts
        </Typography>
        {outreach.length === 0 ? (
          <Typography color="text.secondary">No drafts yet.</Typography>
        ) : (
          <Stack spacing={2} divider={<Divider flexItem />}>
            {outreach.map((o) => (
              <Box key={o.id}>
                <Stack direction="row" alignItems="center" spacing={1} sx={{ mb: 0.5 }}>
                  <Chip label={o.channel} size="small" variant="outlined" />
                  <Typography variant="subtitle2" sx={{ flexGrow: 1 }}>
                    {o.contactName}
                  </Typography>
                  <Button size="small" onClick={() => copy(o)}>
                    Copy
                  </Button>
                </Stack>
                {o.subject && (
                  <Typography variant="body2" sx={{ fontWeight: 600 }}>
                    {o.subject}
                  </Typography>
                )}
                <Typography variant="body2" color="text.secondary" sx={{ whiteSpace: 'pre-wrap' }}>
                  {o.body}
                </Typography>
              </Box>
            ))}
          </Stack>
        )}
      </CardContent>
    </Card>
  );
}

export default function JobDetailPage() {
  const { jobKey } = useParams<{ jobKey: string }>();
  const { data: job, isLoading, error } = useJob(jobKey);
  const { data: runs = [] } = useAgentRuns(jobKey);
  const [tab, setTab] = useState(0);

  return (
    <QueryState isLoading={isLoading} error={error}>
      {!job ? (
        <Alert severity="warning">No opportunity found for “{jobKey}”.</Alert>
      ) : (
        <>
          <Breadcrumbs sx={{ mb: 1 }}>
            <Link component={RouterLink} to="/" underline="hover">
              Digest
            </Link>
            <Typography color="text.primary">{job.company}</Typography>
          </Breadcrumbs>

          <Stack direction="row" alignItems="center" spacing={2} sx={{ mb: 3 }}>
            <Box sx={{ flexGrow: 1 }}>
              <Typography variant="h4" sx={{ fontWeight: 700 }}>
                {job.title}
              </Typography>
              <Typography color="text.secondary">
                {job.company}
                {job.location ? ` · ${job.location}` : ''}
              </Typography>
            </Box>
            <Chip label={prettyStage(job.stage)} color={stageColor(job.stage)} />
            {job.absoluteUrl && (
              <Button size="small" href={job.absoluteUrl} target="_blank" rel="noreferrer">
                View posting
              </Button>
            )}
          </Stack>

          <Grid container spacing={3}>
            <Grid size={{ xs: 12, md: 4 }}>
              <Stack spacing={3}>
                <Card variant="outlined">
                  <CardContent>
                    <Typography variant="h6" sx={{ mb: 1.5 }}>
                      Analysis
                    </Typography>
                    {job.analysis ? (
                      <AnalysisPanel analysis={job.analysis} />
                    ) : (
                      <Typography color="text.secondary">Not analyzed yet.</Typography>
                    )}
                  </CardContent>
                </Card>

                <Card variant="outlined">
                  <CardContent>
                    <Typography variant="h6" sx={{ mb: 1.5 }}>
                      Agent trace
                    </Typography>
                    <AgentTimeline runs={runs} />
                  </CardContent>
                </Card>

                <ContactsCard contacts={job.contacts ?? []} />

                <OutreachCard outreach={job.outreach ?? []} />

                {job.description && (
                  <Card variant="outlined">
                    <CardContent>
                      <Typography variant="h6" sx={{ mb: 1 }}>
                        Job description
                      </Typography>
                      <Typography variant="body2" color="text.secondary" sx={{ whiteSpace: 'pre-wrap' }}>
                        {job.description}
                      </Typography>
                    </CardContent>
                  </Card>
                )}
              </Stack>
            </Grid>

            <Grid size={{ xs: 12, md: 8 }}>
              <Card variant="outlined">
                <CardContent>
                  {job.artifacts.length === 0 ? (
                    <Typography color="text.secondary">No drafts yet for this role.</Typography>
                  ) : (
                    <>
                      <Tabs value={tab} onChange={(_, v) => setTab(v)} sx={{ mb: 2 }}>
                        {job.artifacts.map((a) => (
                          <Tab key={a.id} label={`${prettyStage(a.kind)} v${a.version}`} />
                        ))}
                      </Tabs>
                      <Divider sx={{ mb: 2 }} />
                      {job.artifacts[tab] && (
                        <ArtifactReview artifact={job.artifacts[tab]} jobKey={job.jobKey} />
                      )}
                    </>
                  )}
                </CardContent>
              </Card>
            </Grid>
          </Grid>
        </>
      )}
    </QueryState>
  );
}
