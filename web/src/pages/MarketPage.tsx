import {
  Box,
  Card,
  CardContent,
  Chip,
  Grid2 as Grid,
  LinearProgress,
  Stack,
  Typography,
} from '@mui/material';
import { useMarketIntel } from '../api/hooks';
import type { Count } from '../api/types';
import QueryState from '../ui/QueryState';
import { formatMoney, prettyStage } from '../ui/format';

function StatCard({ label, value, hint }: { label: string; value: string; hint?: string }) {
  return (
    <Card variant="outlined">
      <CardContent>
        <Typography variant="caption" color="text.secondary">
          {label}
        </Typography>
        <Typography variant="h4" sx={{ fontWeight: 700, lineHeight: 1.2 }}>
          {value}
        </Typography>
        {hint && (
          <Typography variant="caption" color="text.secondary">
            {hint}
          </Typography>
        )}
      </CardContent>
    </Card>
  );
}

/** A labelled horizontal bar list — count relative to the largest count in the set. */
function BarList({
  title,
  rows,
  color = 'primary',
  prettify = false,
  empty,
}: {
  title: string;
  rows: { label: string; count: number }[];
  color?: 'primary' | 'secondary' | 'info';
  prettify?: boolean;
  empty: string;
}) {
  const max = rows.reduce((m, r) => Math.max(m, r.count), 0);
  return (
    <Card variant="outlined" sx={{ height: '100%' }}>
      <CardContent>
        <Typography variant="h6" sx={{ mb: 1.5 }}>
          {title}
        </Typography>
        {rows.length === 0 ? (
          <Typography color="text.secondary">{empty}</Typography>
        ) : (
          <Stack spacing={1.25}>
            {rows.map((r) => (
              <Box key={r.label}>
                <Stack direction="row" justifyContent="space-between" sx={{ mb: 0.25 }}>
                  <Typography variant="body2">{prettify ? prettyStage(r.label) : r.label}</Typography>
                  <Typography variant="body2" color="text.secondary">
                    {r.count}
                  </Typography>
                </Stack>
                <LinearProgress
                  variant="determinate"
                  color={color}
                  value={max === 0 ? 0 : (r.count / max) * 100}
                  sx={{ height: 8, borderRadius: 4 }}
                />
              </Box>
            ))}
          </Stack>
        )}
      </CardContent>
    </Card>
  );
}

const asRows = (counts: Count[]) => counts.map((c) => ({ label: c.label, count: c.count }));

export default function MarketPage() {
  const market = useMarketIntel();

  return (
    <>
      <Typography variant="h4" sx={{ fontWeight: 700, mb: 0.5 }}>
        Market Intelligence
      </Typography>
      <Typography color="text.secondary" sx={{ mb: 3 }}>
        Aggregate signal across every posting the Market Intel agent has read — demanded skills,
        seniority mix, remote policy, hiring velocity, and compensation. Candidate-agnostic; it
        describes the market, not any one opportunity.
      </Typography>

      <QueryState isLoading={market.isLoading} error={market.error}>
        {market.data && (
          <>
            <Grid container spacing={2} sx={{ mb: 3 }}>
              <Grid size={{ xs: 12, sm: 4 }}>
                <StatCard
                  label="Postings analyzed"
                  value={market.data.totalPostings.toLocaleString()}
                  hint="the sample size"
                />
              </Grid>
              <Grid size={{ xs: 12, sm: 4 }}>
                <StatCard
                  label="Typical range"
                  value={
                    market.data.compensation.avgMinAnnual != null &&
                    market.data.compensation.avgMaxAnnual != null
                      ? `${formatMoney(
                          market.data.compensation.avgMinAnnual,
                          market.data.compensation.currency,
                        )}–${formatMoney(
                          market.data.compensation.avgMaxAnnual,
                          market.data.compensation.currency,
                        )}`
                      : '—'
                  }
                  hint={`avg of ${market.data.compensation.postingsWithComp} stated ranges`}
                />
              </Grid>
              <Grid size={{ xs: 12, sm: 4 }}>
                <StatCard
                  label="Full spread"
                  value={
                    market.data.compensation.minAnnual != null &&
                    market.data.compensation.maxAnnual != null
                      ? `${formatMoney(
                          market.data.compensation.minAnnual,
                          market.data.compensation.currency,
                        )}–${formatMoney(
                          market.data.compensation.maxAnnual,
                          market.data.compensation.currency,
                        )}`
                      : '—'
                  }
                  hint="lowest low to highest high"
                />
              </Grid>
            </Grid>

            <Grid container spacing={2}>
              <Grid size={{ xs: 12, md: 6 }}>
                <Card variant="outlined" sx={{ height: '100%' }}>
                  <CardContent>
                    <Typography variant="h6" sx={{ mb: 1.5 }}>
                      Most-demanded technologies
                    </Typography>
                    {market.data.topTechnologies.length === 0 ? (
                      <Typography color="text.secondary">No technologies extracted yet.</Typography>
                    ) : (
                      <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 1 }}>
                        {market.data.topTechnologies.map((t) => (
                          <Chip
                            key={t.technology}
                            label={`${t.technology} · ${t.count}`}
                            variant="outlined"
                          />
                        ))}
                      </Box>
                    )}
                  </CardContent>
                </Card>
              </Grid>

              <Grid size={{ xs: 12, md: 6 }}>
                <BarList
                  title="Hiring velocity by company"
                  rows={asRows(market.data.hiringByCompany)}
                  color="secondary"
                  empty="No postings yet."
                />
              </Grid>

              <Grid size={{ xs: 12, md: 6 }}>
                <BarList
                  title="Seniority mix"
                  rows={asRows(market.data.seniorityDistribution)}
                  prettify
                  empty="No signals yet."
                />
              </Grid>

              <Grid size={{ xs: 12, md: 6 }}>
                <BarList
                  title="Remote policy"
                  rows={asRows(market.data.remoteDistribution)}
                  color="info"
                  prettify
                  empty="No signals yet."
                />
              </Grid>
            </Grid>
          </>
        )}
      </QueryState>
    </>
  );
}
