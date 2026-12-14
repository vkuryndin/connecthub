import { useEffect, useState, type ReactNode } from 'react';
import { Alert, Box, Button, Card, CardContent, CircularProgress, Dialog, DialogActions, DialogContent, DialogTitle, IconButton, Stack, Table, TableBody, TableCell, TableContainer, TableHead, TablePagination, TableRow, Typography } from '@mui/material';
import ContentCopy from '@mui/icons-material/ContentCopy';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { copyText, errorText, keys, type Page, type User } from './api';
import { useSession } from './context';
import { EmptyIllustration, SearchEmptyIllustration, UserAvatar } from './visuals';
export const rowsPerPage = [10, 20, 50, 100];
export function usePaging() { const [page, setPage] = useState(0); const [size, setSize] = useState(20); return { page, size, setPage, setSize: (s: number) => { setSize(s); setPage(0); } }; }
export function PageTitle({ title, subtitle, action }: {
    title: string;
    subtitle?: string;
    action?: ReactNode;
}) { return <Stack direction={{ xs: 'column', sm: 'row' }} justifyContent="space-between" alignItems={{ xs: 'stretch', sm: 'center' }} spacing={2} mb={3}><Box><Typography variant="h4" component="h1" fontWeight={700}>{title}</Typography>{subtitle && <Typography color="text.secondary" mt={0.5}>{subtitle}</Typography>}</Box>{action}</Stack>; }
export function Loading() { return <Box display="flex" justifyContent="center" p={5} role="status" aria-label="Загрузка"><CircularProgress size={30}/></Box>; }
export function Failure({ error, retry }: {
    error: unknown;
    retry?: () => void;
}) { return <Alert severity="error" action={retry ? <Button color="inherit" size="small" onClick={retry}>Повторить</Button> : undefined}>{errorText(error)}</Alert>; }
export function Empty({ title, detail, action, illustrated = true }: {
    title: string;
    detail?: string;
    action?: ReactNode;
    illustrated?: boolean;
}) { return <Box textAlign="center" py={4} px={2}>{illustrated && <EmptyIllustration/>}<Typography variant="h6">{title}</Typography>{detail && <Typography color="text.secondary" mt={1} mb={2}>{detail}</Typography>}{action}</Box>; }
export function SearchEmpty() {
    return <Box textAlign="center" py={4} px={2}>
        <SearchEmptyIllustration/>
        <Typography variant="h6">Ничего не найдено</Typography>
        <Typography color="text.secondary" mt={1}>Попробуйте изменить поисковый запрос или очистить поле поиска.</Typography>
    </Box>;
}
export function UserCell({ user }: {
    user: User;
}) { return <Stack direction="row" alignItems="center" spacing={1.5}><UserAvatar id={user.id} login={user.login}/><Box minWidth={0}><Typography fontWeight={600} sx={{ overflowWrap: 'anywhere' }}>{user.login}</Typography><Typography variant="caption" color="text.secondary">{user.id}</Typography></Box></Stack>; }
export function Copy({ value, label = 'Копировать' }: {
    value: string;
    label?: string;
}) { const { notify } = useSession(); return <IconButton aria-label={label} title={label} onClick={async () => { try {
    await copyText(value);
    notify('Скопировано');
}
catch {
    notify('Не удалось скопировать. Выделите текст вручную.', 'error');
} }}><ContentCopy fontSize="small"/></IconButton>; }
export function CopyButton({ value, label }: {
    value: string;
    label: string;
}) { const { notify } = useSession(); return <Button variant="contained" startIcon={<ContentCopy />} onClick={async () => { try {
    await copyText(value);
    notify('Скопировано');
}
catch {
    notify('Не удалось скопировать. Выделите текст вручную.', 'error');
} }}>{label}</Button>; }
export function Confirm({ title, children, open, onClose, onConfirm, busy = false, label = 'Подтвердить' }: {
    title: string;
    children: ReactNode;
    open: boolean;
    onClose: () => void;
    onConfirm: () => void;
    busy?: boolean;
    label?: string;
}) { return <Dialog open={open} onClose={busy ? undefined : onClose} fullWidth maxWidth="xs"><DialogTitle>{title}</DialogTitle><DialogContent>{children}</DialogContent><DialogActions><Button disabled={busy} onClick={onClose}>Назад</Button><Button color="error" variant="contained" disabled={busy} onClick={onConfirm}>{label}</Button></DialogActions></Dialog>; }
export function useAction<T>(fn: (value: T) => Promise<unknown>, success: string, onSuccess?: () => void) { const { actor, notify } = useSession(); const client = useQueryClient(); return useMutation({ mutationFn: fn, onSuccess: async () => { if (actor)
        await Promise.all(['friends', 'incoming', 'outgoing'].map(kind => client.invalidateQueries({ queryKey: [...keys.user(actor), kind] }))); notify(success); onSuccess?.(); }, onError: e => notify(errorText(e), 'error') }); }
export function PagedTable<T>({ data, paging, columns, renderRow, empty }: {
    data: Page<T>;
    paging: ReturnType<typeof usePaging>;
    columns: string[];
    renderRow: (row: T) => ReactNode;
    empty: ReactNode;
}) {
    const last = Math.max(0, Math.ceil(data.total / paging.size) - 1);
    useEffect(() => { if (paging.page > last)
        paging.setPage(last); }, [paging.page, last, paging.setPage]);
    return <Card><TableContainer><Table aria-label="Список"><TableHead><TableRow>{columns.map(c => <TableCell key={c} sx={{ fontWeight: 700, color: 'text.secondary' }}>{c}</TableCell>)}</TableRow></TableHead><TableBody>{data.items.map(renderRow)}</TableBody></Table></TableContainer>{data.items.length === 0 && empty}<TablePagination component="div" count={data.total} page={Math.min(paging.page, last)} rowsPerPage={paging.size} rowsPerPageOptions={rowsPerPage} onPageChange={(_, p) => paging.setPage(p)} onRowsPerPageChange={e => paging.setSize(Number(e.target.value))} labelRowsPerPage="На странице:" labelDisplayedRows={({ from, to, count }) => `${from}–${to} из ${count}`} getItemAriaLabel={type => type === 'next' ? 'Следующая страница' : type === 'previous' ? 'Предыдущая страница' : type === 'first' ? 'Первая страница' : 'Последняя страница'}/></Card>;
}
export function InfoCard({ title, children }: {
    title: string;
    children: ReactNode;
}) { return <Card><CardContent><Typography fontWeight={700} variant="h6" mb={2}>{title}</Typography>{children}</CardContent></Card>; }
