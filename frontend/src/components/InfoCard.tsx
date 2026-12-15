import { type ReactNode } from 'react';
import { Card, CardContent, Typography } from '@mui/material';
export function InfoCard({ title, children }: {
    title: string;
    children: ReactNode;
}) { return <Card sx={{ minWidth: 0 }}>
        <CardContent>
            <Typography fontWeight={700} variant="h6" mb={2}>
                {title}
            </Typography>
            {children}
        </CardContent>
    </Card>; }
