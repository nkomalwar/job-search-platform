import { Link as RouterLink } from 'react-router-dom';
import {
  Box,
  Card,
  CardContent,
  Chip,
  Divider,
  Grid2 as Grid,
  Link,
  Stack,
  Typography,
} from '@mui/material';
import { useJobs } from '../api/hooks';
import type { Job } from '../api/types';
import QueryState from '../ui/QueryState';
import { prettyStage, priorityColor, scoreColor, stageColor } from '../ui/format';

const SCORE_THRESHOLD = 70; // mirrors tracker.digest.score-threshold

function JobRow({ job }: { job: Job }) {
  return (
    <Stack
      direction="row"
      alignItems="center"
      spacing={2}
      sx={{ py: 1, '&:hover': { bgcolor: 'action.hover' }, px: 1, borderRadius: 1 }}
    >
      <Box sx={{ flexGrow: 1, minWidth: 0 }}>
        <Link component={RouterLink} to={`/jobs/${encodeURIComponent(job.jobKey)}`} underline="hover">
          <Typography noWrap sx={{ fontWeight: 600 }}>
            {job.title}
          </Typography>
        </Link>
        <Typography variant="body2" color="text.secondary" noWrap>
          {job.company}
          {job.location ? ` · ${job.location}` : ''}
        </Typography>
      </Box>
      {job.analysis && (
        <>
          <Chip label={job.analysis.priority} color={priorityColor(job.analysis.priority)} size="small" />
          <Chip
            label={job.analysis.overallScore}
            color={scoreColor(job.analysis.overallScore)}
            size="small"
          />
        </>
      )}
      <Chip label={prettyStage(job.stage)} color={stageColor(job.stage)} size="small" variant="outlined" />
    </Stack>
  );
}

export default function HomePage() {
  const { data: jobs = [], isLoading, error } = useJobs(0, 100);

  const topOpportunities = jobs.filter(
    (j) => j.analysis && j.analysis.overallScore >= SCORE_THRESHOLD,
  );
  const draftsAwaiting = jobs.filter((j) =>
    j.artifacts.some((a) => a.status === 'DRAFT'),
  );

  return (
    <QueryState isLoading={isLoading} error={error}>
      <Typography variant="h4" sx={{ fontWeight: 700, mb: 0.5 }}>
        Daily Digest
      </Typography>
      <Typography color="text.secondary" sx={{ mb: 3 }}>
        Your action list — top-scored opportunities and drafts awaiting review.
      </Typography>

      <Grid container spacing={3}>
        <Grid size={{ xs: 12, md: 6 }}>
          <Card variant="outlined">
            <CardContent>
              <Typography variant="h6" sx={{ mb: 1 }}>
                Top opportunities{' '}
                <Typography component="span" color="text.secondary">
                  (score ≥ {SCORE_THRESHOLD})
                </Typography>
              </Typography>
              <Divider sx={{ mb: 1 }} />
              {topOpportunities.length === 0 ? (
                <Typography color="text.secondary">Nothing above threshold yet.</Typography>
              ) : (
                topOpportunities.map((j) => <JobRow key={j.jobKey} job={j} />)
              )}
            </CardContent>
          </Card>
        </Grid>

        <Grid size={{ xs: 12, md: 6 }}>
          <Card variant="outlined">
            <CardContent>
              <Typography variant="h6" sx={{ mb: 1 }}>
                Drafts awaiting review
              </Typography>
              <Divider sx={{ mb: 1 }} />
              {draftsAwaiting.length === 0 ? (
                <Typography color="text.secondary">No drafts pending. 🎉</Typography>
              ) : (
                draftsAwaiting.map((j) => <JobRow key={j.jobKey} job={j} />)
              )}
            </CardContent>
          </Card>
        </Grid>
      </Grid>
    </QueryState>
  );
}
