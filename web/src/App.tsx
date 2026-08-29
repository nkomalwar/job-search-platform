import { Link as RouterLink, Route, Routes, useLocation } from 'react-router-dom';
import {
  AppBar,
  Box,
  Container,
  Tab,
  Tabs,
  Toolbar,
  Typography,
} from '@mui/material';
import HomePage from './pages/HomePage';
import PipelinePage from './pages/PipelinePage';
import JobDetailPage from './pages/JobDetailPage';
import AgentActivityPage from './pages/AgentActivityPage';
import MarketPage from './pages/MarketPage';

const NAV = [
  { label: 'Daily Digest', path: '/' },
  { label: 'Pipeline', path: '/pipeline' },
  { label: 'Market', path: '/market' },
  { label: 'Agent Activity', path: '/agents' },
];

export default function App() {
  const location = useLocation();
  // Highlight the matching top-level tab; job detail pages fall under no tab.
  const current = NAV.find((n) =>
    n.path === '/' ? location.pathname === '/' : location.pathname.startsWith(n.path),
  );

  return (
    <Box sx={{ minHeight: '100vh' }}>
      <AppBar position="sticky" color="default" elevation={1}>
        <Toolbar>
          <Typography variant="h6" sx={{ fontWeight: 700, mr: 4 }}>
            Job Search
          </Typography>
          <Tabs value={current?.path ?? false} textColor="primary" indicatorColor="primary">
            {NAV.map((n) => (
              <Tab key={n.path} value={n.path} label={n.label} component={RouterLink} to={n.path} />
            ))}
          </Tabs>
        </Toolbar>
      </AppBar>

      <Container maxWidth="xl" sx={{ py: 3 }}>
        <Routes>
          <Route path="/" element={<HomePage />} />
          <Route path="/pipeline" element={<PipelinePage />} />
          <Route path="/market" element={<MarketPage />} />
          <Route path="/agents" element={<AgentActivityPage />} />
          <Route path="/jobs/:jobKey" element={<JobDetailPage />} />
        </Routes>
      </Container>
    </Box>
  );
}
