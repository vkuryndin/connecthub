import { useState, type FormEvent } from 'react';
import { Box, Button, Dialog, DialogActions, DialogContent, DialogTitle, Divider, Stack, TextField, Typography } from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { api, keys } from '../api';
import { Empty } from '../components/EmptyStates';
import { Failure, Loading } from '../components/Feedback';
import { useAction } from '../hooks/useAction';
import { UserCell } from '../components/UserCell';
import { friendButtonLabels } from './friend-eligibility';

export function AddFriend({ open, onClose, id }: {
    open: boolean;
    onClose: () => void;
    id: string;
}) {
    const [input, setInput] = useState('');
    const [term, setTerm] = useState('');
    const query = useQuery({
        queryKey: keys.search(id, term),
        queryFn: ({ signal }) => api.search(id, term, signal),
        enabled: open && term.length > 0,
        staleTime: 0,
        retry: false,
    });
    const action = useAction((recipientId: string) => api.send(id, recipientId), 'Заявка отправлена');

    function search(e: FormEvent) {
        e.preventDefault();
        if (!input.trim() || action.isPending) return;
        if (term === input) {
            void query.refetch();
        } else {
            setTerm(input);
        }
    }

    return <Dialog open={open} onClose={action.isPending ? undefined : onClose} fullWidth maxWidth="sm">
        <DialogTitle>Добавить друга</DialogTitle>
        <DialogContent>
            <Typography color="text.secondary" mb={2}>Введите точный логин или ID пользователя. Регистр символов учитывается.</Typography>
            <Box component="form" onSubmit={search}>
                <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1}>
                    <TextField
                        label="Логин или ID"
                        fullWidth
                        value={input}
                        onChange={e => { setInput(e.target.value); setTerm(''); }}
                        disabled={action.isPending}
                        autoFocus
                        autoComplete="off"/>
                    <Button type="submit" variant="contained" disabled={!input.trim() || action.isPending}>Найти</Button>
                </Stack>
            </Box>
            <Box mt={2}>
                {term && (query.isPending || query.fetchStatus !== 'idle' ? <Loading /> : query.isError ? <Failure error={query.error} retry={() => void query.refetch()}/> : query.data?.length === 0 ? <Empty title="Пользователи не найдены"/> : <Stack divider={<Divider flexItem/>} spacing={2}>
                    {query.data?.map(u => {
                        const state = u.relationship;
                        return <Stack
                            direction={{ xs: 'column', sm: 'row' }}
                            alignItems={{ xs: 'stretch', sm: 'center' }}
                            justifyContent="space-between"
                            spacing={1}
                            key={u.id}>
                            <UserCell user={u}/>
                            <Stack spacing={0.5} alignItems={{ xs: 'stretch', sm: 'flex-end' }}>
                                <Button
                                    variant="contained"
                                    disabled={action.isPending || state !== 'available'}
                                    onClick={() => {
                                        if (state === 'available' && !action.isPending) {
                                            // За время между поиском и отправкой состояние пары могло измениться.
                                            action.mutate(u.id, { onError: () => void query.refetch() });
                                        }
                                    }}>
                                    {friendButtonLabels[state]}
                                </Button>
                                {state === 'incoming' && <Typography variant="caption" color="text.secondary">Ответьте в разделе «Заявки в друзья».</Typography>}
                            </Stack>
                        </Stack>;
                    })}
                </Stack>)}
            </Box>
        </DialogContent>
        <DialogActions>
            <Button onClick={onClose} disabled={action.isPending}>Закрыть</Button>
        </DialogActions>
    </Dialog>;
}
