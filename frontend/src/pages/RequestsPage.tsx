import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Box, Button, Card, Chip, MenuItem, Tab, Tabs, TableCell, TableRow, TextField } from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { api, keys, statusLabels, type Incoming, type Outgoing, type Status } from '../api';
import { SearchField, useListQuery, useSearchInput } from '../list-search';
import { Confirm } from '../components/Confirm';
import { Empty, SearchEmpty } from '../components/EmptyStates';
import { Failure, Loading } from '../components/Feedback';
import { PageTitle } from '../components/PageTitle';
import { PagedTable } from '../components/PagedTable';
import { useAction } from '../hooks/useAction';
import { usePaging } from '../hooks/usePaging';
import { UserCell } from '../components/UserCell';
import { useActorId, incomingUser, outgoingUser } from '../hooks/user-queries';
import { IncomingActions } from '../features/IncomingActions';
const statuses: Status[] = ['pending', 'accepted', 'rejected', 'cancelled'];
export function RequestsPage() {
    const id = useActorId();
    const [params, setParams] = useSearchParams();
    const outgoing = params.get('tab') === 'outgoing';
    const filter = statuses.includes(params.get('status') as Status) ? params.get('status') as Status : undefined;
    const p = usePaging();
    const { setPage } = p;
    useEffect(() => { setPage(0); }, [outgoing, filter, setPage]);
    const search = useSearchInput(p);
    const inCount = useQuery({ queryKey: keys.incoming(id, 0, 5), queryFn: ({ signal }) => api.incoming(id, 0, 5, signal) });
    const outCount = useQuery({ queryKey: keys.outgoing(id, 0, 1, 'pending'), queryFn: ({ signal }) => api.outgoing(id, 0, 1, 'pending', signal) });
    const incoming = useListQuery<Incoming>({ id, kind: 'incoming', paging: p, term: search.term, pageKey: keys.incoming(id, p.page, p.size), fetchPage: (page, size, signal) => api.incoming(id, page, size, signal), user: incomingUser, enabled: !outgoing });
    const sent = useListQuery<Outgoing>({ id, kind: 'outgoing', status: filter, paging: p, term: search.term, pageKey: keys.outgoing(id, p.page, p.size, filter), fetchPage: (page, size, signal) => api.outgoing(id, page, size, filter, signal), user: outgoingUser, enabled: outgoing });
    const [confirm, setConfirm] = useState<{
        rid: string;
        login: string;
        decision: 'reject' | 'cancel';
    } | null>(null);
    const action = useAction(({ rid, decision }: {
        rid: string;
        decision: 'accept' | 'reject' | 'cancel';
    }) => api.decide(id, rid, decision), 'Заявка обработана', () => setConfirm(null));
    return <>
        <PageTitle title="Заявки в друзья" subtitle="Управление входящими и исходящими заявками"/>
        <Card sx={{ mb: 2 }}>
            <Tabs
                    value={outgoing ? 'outgoing' : 'incoming'}
                    onChange={(_, v: string) => { p.setPage(0); setParams(v === 'outgoing' ? { tab: 'outgoing' } : {}); }}
                    variant="fullWidth">
                <Tab value="incoming" label={`Входящие (${inCount.data?.total ?? '—'})`}/>
                <Tab value="outgoing" label={`Исходящие (${outCount.data?.total ?? '—'})`}/>
            </Tabs>
        </Card>
        <Box sx={{ display: 'grid', gridTemplateColumns: {
                xs: 'minmax(0, 1fr)',
                sm: outgoing ? 'minmax(0, 220px) minmax(0, 420px)' : 'minmax(0, 420px)',
            }, gap: 2, alignItems: 'center', mb: 2 }}>

            {outgoing && <TextField
                    select
                    size="small"
                    label="Статус"
                    value={filter ?? 'all'}
                    onChange={e => { p.setPage(0); setParams({ tab: 'outgoing', ...(e.target.value !== 'all' ? { status: e.target.value } : {}) }); }}
                    fullWidth>
                <MenuItem value="all">Все заявки</MenuItem>
                {statuses.map(s => <MenuItem key={s} value={s}>
                    {statusLabels[s]}
                </MenuItem>)}
            </TextField>}

            <SearchField search={search} inline/>

        </Box>
        {(outgoing ? sent : incoming).isError && (outgoing ? sent : incoming).data && <Box mb={2}>
            <Failure error={(outgoing ? sent : incoming).error} retry={() => void (outgoing ? sent : incoming).refetch()}/>
        </Box>}
        {outgoing ? <>
            {search.waiting || sent.isPending ? <Loading /> : !sent.data ? <Failure error={sent.error} retry={() => void sent.refetch()}/> : <PagedTable<Outgoing>
                data={sent.data}
                paging={p}
                columns={['Получатель', 'Статус', 'Действия']}
                empty={search.term ? <SearchEmpty /> : <Empty title="Исходящих заявок нет"/>}
                renderRow={r => <TableRow key={r.id}>
                <TableCell>
                    <UserCell user={{ id: r.recipientId, login: r.recipientLogin }}/>
                </TableCell>
                <TableCell>
                    <Chip
                        label={statusLabels[r.status]}
                        size="small"
                        color={r.status === 'accepted' ? 'success' : r.status === 'rejected' ? 'error' : r.status === 'pending' ? 'warning' : 'default'}
                        variant="outlined"/>
                </TableCell>
                <TableCell>
                    {r.status === 'pending' ? <Button
                            size="small"
                            variant="outlined"
                            color="inherit"
                            disabled={action.isPending}
                            onClick={() => setConfirm({ rid: r.id, login: r.recipientLogin, decision: 'cancel' })}>Отменить</Button> : '—'}
                </TableCell>
            </TableRow>}/>}
        </> : search.waiting || incoming.isPending ? <Loading /> : !incoming.data ? <Failure error={incoming.error} retry={() => void incoming.refetch()}/> : <PagedTable<Incoming>
            data={incoming.data}
            paging={p}
            columns={['Отправитель', 'Действия']}
            empty={search.term ? <SearchEmpty /> : <Empty title="Нет входящих заявок"/>}
            renderRow={r => <TableRow key={r.id}>
            <TableCell>
                <UserCell user={{ id: r.senderId, login: r.senderLogin }}/>
            </TableCell>
            <TableCell>
                <IncomingActions
                    id={r.id}
                    req={r}
                    busy={action.isPending}
                    onAccept={rid => action.mutate({ rid, decision: 'accept' })}
                    onReject={r => setConfirm({ rid: r.id, login: r.senderLogin, decision: 'reject' })}/>
            </TableCell>
        </TableRow>}/>}
        <Confirm
                title={confirm?.decision === 'reject' ? 'Отклонить заявку?' : 'Отменить заявку?'}
                open={!!confirm}
                onClose={() => setConfirm(null)}
                onConfirm={() => confirm && action.mutate({ rid: confirm.rid, decision: confirm.decision })}
                busy={action.isPending}
                label={confirm?.decision === 'reject' ? 'Отклонить заявку' : 'Отменить заявку'}>Подтвердите действие для заявки пользователя {confirm?.login}.</Confirm>
    </>;
}
