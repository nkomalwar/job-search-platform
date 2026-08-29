import { Box, Chip, LinearProgress, Stack, Typography } from '@mui/material';
import type { Analysis } from '../api/types';
import { priorityColor, scoreColor } from './format';

// LinearProgress doesn't accept 'default' — fall back to 'inherit' for below-threshold scores.
const barColor = (value: number) => {
  const c = scoreColor(value);
  return c === 'default' ? 'inherit' : c;
};

function ScoreBar({ label, value }: { label: string; value: number }) {
  return (
    <Box>
      <Stack direction="row" justifyContent="space-between">
        <Typography variant="caption" color="text.secondary">
          {label}
        </Typography>
        <Typography variant="caption" sx={{ fontWeight: 600 }}>
          {value}
        </Typography>
      </Stack>
      <LinearProgress
        variant="determinate"
        value={Math.min(100, Math.max(0, value))}
        color={barColor(value)}
        sx={{ height: 6, borderRadius: 3 }}
      />
    </Box>
  );
}

export default function AnalysisPanel({ analysis }: { analysis: Analysis }) {
  return (
    <Stack spacing={1.5}>
      <Stack direction="row" spacing={1} alignItems="center">
        <Chip
          label={`Overall ${analysis.overallScore}`}
          color={scoreColor(analysis.overallScore)}
          size="small"
        />
        <Chip label={analysis.priority} color={priorityColor(analysis.priority)} size="small" />
      </Stack>

      <ScoreBar label="Resume fit" value={analysis.resumeFitScore} />
      <ScoreBar label="Seniority fit" value={analysis.seniorityFitScore} />
      <ScoreBar label="Relocation likelihood" value={analysis.relocationLikelihood} />

      {analysis.missingSkills.length > 0 && (
        <Box>
          <Typography variant="caption" color="text.secondary">
            Missing / under-emphasized skills
          </Typography>
          <Stack direction="row" spacing={0.5} flexWrap="wrap" useFlexGap sx={{ mt: 0.5 }}>
            {analysis.missingSkills.map((s) => (
              <Chip key={s} label={s} size="small" variant="outlined" />
            ))}
          </Stack>
        </Box>
      )}

      {analysis.rationale && (
        <Typography variant="body2" color="text.secondary">
          {analysis.rationale}
        </Typography>
      )}
    </Stack>
  );
}
