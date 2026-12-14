import { useState, type FormEvent } from 'react';
import { Box, Button, Dialog, DialogActions, DialogContent, DialogTitle, Divider, Stack, TextField, Typography } from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { api, keys } from '../api';
import { Empty } from '../components/EmptyStates';
import { Failure, Loading } from '../components/Feedback';
import { useAction } from '../hooks/useAction';
import { UserCell } from '../components/UserCell';
export function AddFriend({ open, onClose, id }: {
    open: boolean;
    onClose: () => void;
    id: string;
}) { const [input, setInput] = useState(''); const [term, setTerm] = useState(''); const [sent, setSent] = useState<Set<string>>(new Set()); const query = useQuery({ queryKey: keys.search(id, term), queryFn: ({ signal }) => api.search(id, term, signal), enabled: open && term.length > 0 }); const action = useAction((recipientId: string) => api.send(id, recipientId), 'Заявка отправлена'); function search(e: FormEvent) { e.preventDefault(); setTerm(input); setSent(new Set()); } return <Dialog open={open} onClose={action.isPending ? undefined : onClose} fullWidth maxWidth="sm">
        <DialogTitle>Добавить друга</DialogTitle>
        <DialogContent>
            <Typography color="text.secondary" mb={2}>Введите точный логин или ID пользователя. Регистр символов учитывается.</Typography>
            <Box component="form" onSubmit={search}>
                <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1}>
                    <TextField
                        label="Логин или ID"
                        fullWidth
                        value={input}
                        onChange={e => setInput(e.target.value)}
                        autoFocus
                        autoComplete="off"/>
                    <Button type="submit" variant="contained" disabled={!input.trim() || action.isPending}>Найти</Button>
                </Stack>
            </Box>
            <Box mt={2}>
                {term && (query.isPending ? <Loading /> : query.isError ? <Failure error={query.error} retry={() => void query.refetch()}/> : query.data?.length === 0 ? <Empty title="Пользователи не найдены" illustrated={false}/> : <Stack divider={<Divider flexItem/>} spacing={2}>
                    {query.data?.map(u => <Stack
                            direction={{ xs: 'column', sm: 'row' }}
                            alignItems={{ xs: 'stretch', sm: 'center' }}
                            justifyContent="space-between"
                            spacing={1}
                            key={u.id}>
                        <UserCell user={u}/>
                        <Button
                                variant="contained"
                                disabled={action.isPending || sent.has(u.id)}
                                onClick={() => action.mutate(u.id, { onSuccess: () => setSent(prev => new Set([...prev, u.id])) })}>
                            {sent.has(u.id) ? 'Заявка отправлена' : 'Отправить заявку'}
                        </Button>
                    </Stack>)}
                </Stack>)}
            </Box>
        </DialogContent>
        <DialogActions>
            <Button onClick={onClose} disabled={action.isPending}>Закрыть</Button>
        </DialogActions>
    </Dialog>; }
