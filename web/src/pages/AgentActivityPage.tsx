import { Link as RouterLink } from 'react-router-dom';
import {
  Box,
  Card,
  CardContent,
  Chip,
  Grid2 as Grid,
  Link,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material';
import { useAgentMetrics, useRecentRuns } from '../api/hooks';
import QueryState from '../ui/QueryState';
import { formatInstant, formatMillis } from '../ui/format';

function MetricCard({
  agent,
  runs,
  totalTokens,
  avgLatencyMillis,
  errors,
}: {
  agent: string;
  runs: number;
  totalTokens: number;
  avgLatencyMillis: number;
  errors: number;
}) {
  return (
    <Card variant="outlined">
      <CardContent>
        <Stack direction="row" alignItems="center" justifyContent="space-between">
          <Typography variant="h6" sx={{ fontWeight: 700 }}>
            {agent}
          </Typography>
          {errors > 0 && <Chip label={`${errors} err`} color="error" size="small" />}
        </Stack>
        <Grid container spacing={1} sx={{ mt: 0.5 }}>
          <Grid size={4}>
            <Typography variant="caption" color="text.secondary">Runs</Typography>
            <Typography variant="h6">{runs}</Typography>
          </Grid>
          <Grid size={4}>
            <Typography variant="caption" color="text.secondary">Tokens</Typography>
            <Typography variant="h6">{totalTokens.toLocaleString()}</Typography>
          </Grid>
          <Grid size={4}>
            <Typography variant="caption" color="text.secondary">Avg latency</Typography>
            <Typography variant="h6">{formatMillis(avgLatencyMillis)}</Typography>
          </Grid>
        </Grid>
      </CardContent>
    </Card>
  );
}

export default function AgentActivityPage() {
  const metrics = useAgentMetrics();
  const recent = useRecentRuns(50);

  return (
    <>
      <Typography variant="h4" sx={{ fontWeight: 700, mb: 0.5 }}>
        Agent Activity
      </Typography>
      <Typography color="text.secondary" sx={{ mb: 3 }}>
        Per-agent throughput, token cost, and the live run feed. Auto-refreshes every 10s.
      </Typography>

      <QueryState isLoading={metrics.isLoading} error={metrics.error}>
        <Grid container spacing={2} sx={{ mb: 4 }}>
          {(metrics.data ?? []).map((m) => (
            <Grid size={{ xs: 12, sm: 6, md: 3 }} key={m.agent}>
              <MetricCard {...m} />
            </Grid>
          ))}
          {(metrics.data ?? []).length === 0 && (
            <Grid size={12}>
              <Typography color="text.secondary">No agent runs recorded yet.</Typography>
            </Grid>
          )}
        </Grid>
      </QueryState>

      <Typography variant="h6" sx={{ mb: 1 }}>
        Recent runs
      </Typography>
      <QueryState isLoading={recent.isLoading} error={recent.error}>
        <Card variant="outlined">
          <Box sx={{ overflowX: 'auto' }}>
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>When</TableCell>
                  <TableCell>Agent</TableCell>
                  <TableCell>Phase</TableCell>
                  <TableCell>Status</TableCell>
                  <TableCell align="right">Latency</TableCell>
                  <TableCell align="right">Tokens</TableCell>
                  <TableCell>Job</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {(recent.data ?? []).map((r) => (
                  <TableRow key={r.id} hover>
                    <TableCell>{formatInstant(r.occurredAt)}</TableCell>
                    <TableCell>{r.agent}</TableCell>
                    <TableCell>{r.phase}</TableCell>
                    <TableCell>
                      <Chip
                        label={r.status}
                        size="small"
                        color={r.status === 'OK' ? 'success' : 'error'}
                      />
                    </TableCell>
                    <TableCell align="right">{formatMillis(r.latencyMillis)}</TableCell>
                    <TableCell align="right">{r.totalTokens > 0 ? r.totalTokens : '—'}</TableCell>
                    <TableCell>
                      <Link
                        component={RouterLink}
                        to={`/jobs/${encodeURIComponent(r.jobKey)}`}
                        underline="hover"
                      >
                        {r.jobKey}
                      </Link>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </Box>
        </Card>
      </QueryState>
    </>
  );
}
