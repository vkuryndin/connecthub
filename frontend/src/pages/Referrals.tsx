import { Alert, Box, TableCell, TableRow, Typography } from '@mui/material';
import { api, keys, type User } from '../api';
import { SearchField, useListQuery, useSearchInput } from '../list-search';
import { ReferralArtwork } from '../visuals/ReferralArtwork';
import { Empty, SearchEmpty } from '../components/EmptyStates';
import { Failure, Loading } from '../components/Feedback';
import { PageTitle } from '../components/PageTitle';
import { PagedTable } from '../components/PagedTable';
import { usePaging } from '../hooks/usePaging';
import { UserCell } from '../components/UserCell';
import { useActorId, asUser } from '../hooks/user-queries';
import { CodeCard } from '../features/CodeCard';
export function Referrals() { const id = useActorId(); const p = usePaging(); const search = useSearchInput(p); const query = useListQuery<User>({ id, kind: 'referrals', paging: p, term: search.term, pageKey: keys.referrals(id, p.page, p.size), fetchPage: (page, size, signal) => api.referrals(id, page, size, signal), user: asUser }); return <>
        <PageTitle title="Мои приглашения" subtitle="Приглашайте знакомых в ConnectHub"/>
        <Box display="grid" gridTemplateColumns={{ xs: '1fr', md: 'minmax(0,1.2fr) minmax(0,1fr)' }} gap={2} mb={3}>
            <CodeCard id={id} full/>
            <ReferralArtwork total={query.data?.sourceTotal ?? query.data?.total}/>
        </Box>
        <Typography variant="h6" mb={2} fontWeight={700}>Приглашённые пользователи</Typography>
        <SearchField search={search}/>
        {query.isError && query.data && <Box mb={2}>
            <Failure error={query.error} retry={() => void query.refetch()}/>
        </Box>}
        {search.waiting || query.isPending ? <Loading /> : !query.data ? <Failure error={query.error} retry={() => void query.refetch()}/> : <PagedTable
            data={query.data}
            paging={p}
            columns={['Логин / ID']}
            empty={search.term ? <SearchEmpty /> : <Empty title="У вас пока нет приглашённых" detail="Поделитесь реферальной ссылкой со знакомыми."/>}
            renderRow={u => <TableRow key={u.id}>
            <TableCell>
                <UserCell user={u}/>
            </TableCell>
        </TableRow>}/>}
        <Alert severity="info" sx={{ mt: 2 }}>Приглашённые пользователи остаются в этом списке, даже если вы удалите их из друзей.</Alert>
    </>; }
