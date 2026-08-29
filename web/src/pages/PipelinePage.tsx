import { useMemo } from 'react';
import { useNavigate } from 'react-router-dom';
import { DragDropContext, Draggable, Droppable, type DropResult } from '@hello-pangea/dnd';
import { Box, Card, CardContent, Chip, Stack, Typography } from '@mui/material';
import { useJobs, useStageTransition } from '../api/hooks';
import type { Job, Stage } from '../api/types';
import { STAGES } from '../api/types';
import QueryState from '../ui/QueryState';
import { prettyStage, scoreColor } from '../ui/format';

function Column({ stage, jobs, onOpen }: { stage: Stage; jobs: Job[]; onOpen: (k: string) => void }) {
  return (
    <Box sx={{ minWidth: 260, width: 260, flexShrink: 0 }}>
      <Stack direction="row" alignItems="center" justifyContent="space-between" sx={{ mb: 1, px: 0.5 }}>
        <Typography variant="subtitle2" sx={{ fontWeight: 700 }}>
          {prettyStage(stage)}
        </Typography>
        <Chip label={jobs.length} size="small" />
      </Stack>
      <Droppable droppableId={stage}>
        {(provided, snapshot) => (
          <Box
            ref={provided.innerRef}
            {...provided.droppableProps}
            sx={{
              bgcolor: snapshot.isDraggingOver ? 'action.selected' : 'action.hover',
              borderRadius: 2,
              p: 1,
              minHeight: 120,
              transition: 'background-color 120ms',
            }}
          >
            {jobs.map((job, index) => (
              <Draggable key={job.jobKey} draggableId={job.jobKey} index={index}>
                {(dp) => (
                  <Card
                    ref={dp.innerRef}
                    {...dp.draggableProps}
                    {...dp.dragHandleProps}
                    variant="outlined"
                    onClick={() => onOpen(job.jobKey)}
                    sx={{ mb: 1, cursor: 'pointer' }}
                  >
                    <CardContent sx={{ '&:last-child': { pb: 1.5 }, py: 1.5 }}>
                      <Typography variant="body2" sx={{ fontWeight: 600 }} noWrap>
                        {job.title}
                      </Typography>
                      <Stack direction="row" justifyContent="space-between" alignItems="center" sx={{ mt: 0.5 }}>
                        <Typography variant="caption" color="text.secondary" noWrap>
                          {job.company}
                        </Typography>
                        {job.analysis && (
                          <Chip
                            label={job.analysis.overallScore}
                            color={scoreColor(job.analysis.overallScore)}
                            size="small"
                          />
                        )}
                      </Stack>
                    </CardContent>
                  </Card>
                )}
              </Draggable>
            ))}
            {provided.placeholder}
          </Box>
        )}
      </Droppable>
    </Box>
  );
}

export default function PipelinePage() {
  const { data: jobs = [], isLoading, error } = useJobs(0, 200);
  const transition = useStageTransition();
  const navigate = useNavigate();

  const byStage = useMemo(() => {
    const map = new Map<Stage, Job[]>();
    STAGES.forEach((s) => map.set(s, []));
    jobs.forEach((j) => map.get(j.stage)?.push(j));
    return map;
  }, [jobs]);

  const onDragEnd = (result: DropResult) => {
    const { destination, draggableId, source } = result;
    if (!destination || destination.droppableId === source.droppableId) return;
    transition.mutate({ jobKey: draggableId, stage: destination.droppableId as Stage });
  };

  return (
    <QueryState isLoading={isLoading} error={error}>
      <Typography variant="h4" sx={{ fontWeight: 700, mb: 0.5 }}>
        Pipeline
      </Typography>
      <Typography color="text.secondary" sx={{ mb: 3 }}>
        Drag a card to move an opportunity through the CRM stages. Click to open details.
      </Typography>

      <DragDropContext onDragEnd={onDragEnd}>
        <Stack direction="row" spacing={2} sx={{ overflowX: 'auto', pb: 2 }}>
          {STAGES.map((stage) => (
            <Column
              key={stage}
              stage={stage}
              jobs={byStage.get(stage) ?? []}
              onOpen={(k) => navigate(`/jobs/${encodeURIComponent(k)}`)}
            />
          ))}
        </Stack>
      </DragDropContext>
    </QueryState>
  );
}
