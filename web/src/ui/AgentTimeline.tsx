import { Box, Chip, Stack, Typography } from '@mui/material';
import type { AgentRun } from '../api/types';
import { formatInstant, formatMillis } from './format';

/** Compact vertical trace: each agent step for one jobKey, oldest first. */
export default function AgentTimeline({ runs }: { runs: AgentRun[] }) {
  if (runs.length === 0) {
    return <Typography color="text.secondary">No agent runs recorded yet.</Typography>;
  }
  return (
    <Stack spacing={1.5}>
      {runs.map((r) => {
        const ok = r.status === 'OK';
        return (
          <Stack key={r.id} direction="row" spacing={1.5} alignItems="flex-start">
            <Box
              sx={{
                mt: 0.75,
                width: 10,
                height: 10,
                borderRadius: '50%',
                bgcolor: ok ? 'success.main' : 'error.main',
                flexShrink: 0,
              }}
            />
            <Box sx={{ flexGrow: 1, minWidth: 0 }}>
              <Stack direction="row" spacing={1} alignItems="center">
                <Typography variant="body2" sx={{ fontWeight: 600 }}>
                  {r.agent}
                </Typography>
                <Chip label={r.phase} size="small" variant="outlined" />
                <Typography variant="caption" color="text.secondary">
                  {formatMillis(r.latencyMillis)}
                </Typography>
              </Stack>
              <Typography variant="caption" color="text.secondary">
                {formatInstant(r.occurredAt)}
                {r.model ? ` · ${r.model}` : ''}
                {r.totalTokens > 0 ? ` · ${r.totalTokens} tok` : ''}
              </Typography>
              {r.detail && (
                <Typography variant="caption" display="block" color={ok ? 'text.secondary' : 'error.main'}>
                  {r.detail}
                </Typography>
              )}
            </Box>
          </Stack>
        );
      })}
    </Stack>
  );
}
