import { Button, Stack } from '@mui/material';
import { type Incoming } from '../api';
export function IncomingActions({ id, req, busy, onAccept, onReject }: {
    id: string;
    req: Incoming;
    busy: boolean;
    onAccept: (id: string) => void;
    onReject: (req: Incoming) => void;
}) { return <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1}>
        <Button size="small" variant="contained" disabled={busy} onClick={() => onAccept(id)}>Принять</Button>
        <Button size="small" variant="outlined" color="inherit" disabled={busy} onClick={() => onReject(req)}>Отклонить</Button>
    </Stack>; }
