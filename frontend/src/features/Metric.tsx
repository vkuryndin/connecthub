import { Link as RouterLink } from 'react-router-dom';
import { Box, Card, CardActionArea, CardContent, Stack, Typography } from '@mui/material';
import Arrow from '@mui/icons-material/ArrowOutward';
export function Metric({ title, value, to, icon }: {
    title: string;
    value?: number;
    to: string;
    icon: React.ReactNode;
}) { return <Card sx={{ minWidth: 0 }}>
        <CardActionArea component={RouterLink} to={to} sx={{ height: '100%' }}>
            <CardContent>
                <Stack spacing={1.5}>
                    <Stack direction="row" justifyContent="space-between" alignItems="center">
                        <Box sx={{ color: 'primary.main', bgcolor: 'action.selected', borderRadius: 2, p: 1, display: 'inline-flex' }}>
                            {icon}
                        </Box>
                        <Arrow fontSize="small" color="action"/>
                    </Stack>
                    <Typography variant="h4" fontWeight={700}>
                        {value ?? '—'}
                    </Typography>
                    <Typography color="text.secondary">
                        {title}
                    </Typography>
                </Stack>
            </CardContent>
        </CardActionArea>
    </Card>; }
