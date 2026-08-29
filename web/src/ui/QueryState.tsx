import { Alert, Box, CircularProgress } from '@mui/material';
import type { ReactNode } from 'react';

interface Props {
  isLoading: boolean;
  error: unknown;
  children: ReactNode;
}

/** Uniform loading / error framing so every page handles both states the same way. */
export default function QueryState({ isLoading, error, children }: Props) {
  if (isLoading) {
    return (
      <Box sx={{ display: 'flex', justifyContent: 'center', py: 8 }}>
        <CircularProgress />
      </Box>
    );
  }
  if (error) {
    return (
      <Alert severity="error" sx={{ my: 2 }}>
        {error instanceof Error ? error.message : 'Something went wrong loading this view.'}
      </Alert>
    );
  }
  return <>{children}</>;
}
