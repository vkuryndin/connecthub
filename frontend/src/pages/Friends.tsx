import { useState } from 'react';
import { Box, Button, IconButton, Menu, MenuItem, TableCell, TableRow } from '@mui/material';
import PersonAdd from '@mui/icons-material/PersonAddAlt1';
import More from '@mui/icons-material/MoreHoriz';
import { api, keys, type User } from '../api';
import { SearchField, useListQuery, useSearchInput } from '../list-search';
import { Confirm } from '../components/Confirm';
import { Empty, SearchEmpty } from '../components/EmptyStates';
import { Failure, Loading } from '../components/Feedback';
import { PageTitle } from '../components/PageTitle';
import { PagedTable } from '../components/PagedTable';
import { useAction } from '../hooks/useAction';
import { usePaging } from '../hooks/usePaging';
import { UserCell } from '../components/UserCell';
import { useActorId } from '../hooks/user-queries';
import { AddFriend } from '../features/AddFriend';
import { asUser } from '../hooks/user-queries';
export function Friends() {
    const id = useActorId();
    const p = usePaging();
    const search = useSearchInput(p);
    const query = useListQuery<User>({ id, kind: 'friends', paging: p, term: search.term, pageKey: keys.friends(id, p.page, p.size), fetchPage: (page, size, signal) => api.friends(id, page, size, signal), user: asUser });
    const [add, setAdd] = useState(false);
    const [menu, setMenu] = useState<{
        el: HTMLElement;
        user: User;
    } | null>(null);
    const [remove, setRemove] = useState<User | null>(null);
    const mutation = useAction((friendId: string) => api.remove(id, friendId), 'Друг удалён', () => setRemove(null));
    const addButton = <Button variant="contained" startIcon={<PersonAdd />} onClick={() => setAdd(true)}>Добавить друга</Button>;
    return <>
        <PageTitle
            title="Мои друзья"
            subtitle={query.data ? `Всего друзей: ${query.data.sourceTotal ?? query.data.total}` : 'Управление друзьями'}
            action={addButton}/>
        <SearchField search={search}/>
        {query.isError && query.data && <Box mb={2}>
            <Failure error={query.error} retry={() => void query.refetch()}/>
        </Box>}
        {search.waiting || query.isPending ? <Loading /> : !query.data ? <Failure error={query.error} retry={() => void query.refetch()}/> : <PagedTable
            data={query.data}
            paging={p}
            columns={['Логин / ID', 'Действия']}
            empty={search.term ? <SearchEmpty /> : <Empty title="У вас пока нет друзей" detail="Найдите знакомых в ConnectHub." action={addButton}/>}
            renderRow={u => <TableRow key={u.id}>
            <TableCell>
                <UserCell user={u}/>
            </TableCell>
            <TableCell align="right">
                <IconButton aria-label={`Действия ${u.login}`} onClick={e => setMenu({ el: e.currentTarget, user: u })}>
                    <More />
                </IconButton>
            </TableCell>
        </TableRow>}/>}
        <Menu anchorEl={menu?.el} open={!!menu} onClose={() => setMenu(null)}>
            <MenuItem onClick={() => { setRemove(menu?.user ?? null); setMenu(null); }}>Удалить друга</MenuItem>
        </Menu>
        <Confirm
                title="Удалить друга?"
                open={!!remove}
                onClose={() => setRemove(null)}
                onConfirm={() => remove && mutation.mutate(remove.id)}
                busy={mutation.isPending}
                label="Удалить">Вы действительно хотите удалить {remove?.login} из списка друзей? Реферальные отношения сохраняются.</Confirm>
        {add && <AddFriend open={add} onClose={() => setAdd(false)} id={id}/>}
    </>;
}
