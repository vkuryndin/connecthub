import { type ReactNode } from 'react';
import { Box, Stack, Typography } from '@mui/material';
export function PageTitle({ title, subtitle, action }: {
    title: string;
    subtitle?: string;
    action?: ReactNode;
}) { return <Stack
            direction={{ xs: 'column', sm: 'row' }}
            justifyContent="space-between"
            alignItems={{ xs: 'stretch', sm: 'center' }}
            spacing={2}
            mb={3}>
        <Box>
            <Typography
                    variant="h4"
                    component="h1"
                    fontWeight={700}
                    sx={{ fontSize: { xs: '1.65rem', sm: '2.125rem' }, overflowWrap: 'anywhere' }}>
                {title}
            </Typography>
            {subtitle && <Typography color="text.secondary" mt={0.5}>
                {subtitle}
            </Typography>}
        </Box>
        {action}
    </Stack>; }
