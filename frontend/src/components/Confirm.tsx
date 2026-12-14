import { type ReactNode } from 'react';
import { Button, Dialog, DialogActions, DialogContent, DialogTitle } from '@mui/material';
export function Confirm({ title, children, open, onClose, onConfirm, busy = false, label = 'Подтвердить' }: {
    title: string;
    children: ReactNode;
    open: boolean;
    onClose: () => void;
    onConfirm: () => void;
    busy?: boolean;
    label?: string;
}) { return <Dialog open={open} onClose={busy ? undefined : onClose} fullWidth maxWidth="xs">
        <DialogTitle>
            {title}
        </DialogTitle>
        <DialogContent sx={{ overflowWrap: 'anywhere' }}>
            {children}
        </DialogContent>
        <DialogActions>
            <Button disabled={busy} onClick={onClose}>Назад</Button>
            <Button color="error" variant="contained" disabled={busy} onClick={onConfirm}>
                {label}
            </Button>
        </DialogActions>
    </Dialog>; }
