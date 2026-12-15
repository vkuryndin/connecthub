import { useState } from 'react';
import { Link as RouterLink } from 'react-router-dom';
import { Box, Button, Divider, Stack } from '@mui/material';
import People from '@mui/icons-material/PeopleOutline';
import PersonAdd from '@mui/icons-material/PersonAddAlt1';
import Send from '@mui/icons-material/SendOutlined';
import Gift from '@mui/icons-material/CardGiftcard';
import { api, type Incoming } from '../api';
import { WelcomeBanner } from '../visuals/WelcomeBanner';
import { Confirm } from '../components/Confirm';
import { Empty } from '../components/EmptyStates';
import { Failure, Loading } from '../components/Feedback';
import { InfoCard } from '../components/InfoCard';
import { PageTitle } from '../components/PageTitle';
import { useAction } from '../hooks/useAction';
import { UserCell } from '../components/UserCell';
import { useActorId, useProfile, useCounts } from '../hooks/user-queries';
import { Metric } from '../features/Metric';
import { CodeCard } from '../features/CodeCard';
import { IncomingActions } from '../features/IncomingActions';
export function Home() {
    const id = useActorId();
    const profile = useProfile(id);
    const c = useCounts(id);
    const [reject, setReject] = useState<Incoming | null>(null);
    const action = useAction(({ rid, decision }: {
        rid: string;
        decision: 'accept' | 'reject';
    }) => api.decide(id, rid, decision), 'Заявка обработана', () => setReject(null));
    const errors = [c.friends, c.incoming, c.outgoing, c.referrals].filter(q => q.isError);
    return <>
        <PageTitle title="Главная" subtitle="Друзья, заявки и приглашения"/>
        <WelcomeBanner login={profile.data?.login ?? id}/>
        {errors.length > 0 && <Box mb={2}>
            <Failure error={errors[0].error} retry={() => { errors.forEach(q => void q.refetch()); }}/>
        </Box>}
        <Box
                display="grid"
                gridTemplateColumns={{ xs: '1fr', sm: 'repeat(2,minmax(0,1fr))', lg: 'repeat(4,minmax(0,1fr))' }}
                gap={2}
                mb={3}>
            <Metric title="Мои друзья" value={c.friends.data?.total} to="/friends" icon={<People />}/>
            <Metric title="Входящие заявки" value={c.incoming.data?.total} to="/requests" icon={<PersonAdd />}/>
            <Metric
                title="Исходящие заявки"
                value={c.outgoing.data?.total}
                to="/requests?tab=outgoing&status=pending"
                icon={<Send />}/>
            <Metric title="Приглашённые" value={c.referrals.data?.total} to="/referrals" icon={<Gift />}/>
        </Box>
        <Box display="grid" gridTemplateColumns={{ xs: '1fr', lg: 'minmax(0,1fr) minmax(0,1.4fr)' }} gap={3}>
            <CodeCard id={id}/>
            <InfoCard title="Входящие заявки">
                {c.incoming.isPending ? <Loading /> : c.incoming.isError ? <Failure error={c.incoming.error} retry={() => void c.incoming.refetch()}/> : c.incoming.data.items.length === 0 ? <Empty title="Нет новых заявок" detail="Новые заявки в друзья появятся здесь."/> : <Stack divider={<Divider flexItem/>} spacing={2}>
                    {c.incoming.data.items.map(r => <Stack
                            direction={{ xs: 'column', sm: 'row' }}
                            alignItems={{ xs: 'stretch', sm: 'center' }}
                            justifyContent="space-between"
                            spacing={1}
                            key={r.id}>
                        <UserCell user={{ id: r.senderId, login: r.senderLogin }}/>
                        <IncomingActions
                            req={r}
                            id={r.id}
                            busy={action.isPending}
                            onAccept={rid => action.mutate({ rid, decision: 'accept' })}
                            onReject={setReject}/>
                    </Stack>)}
                </Stack>}
                <Button component={RouterLink} to="/requests" sx={{ mt: 2 }}>Все заявки</Button>
            </InfoCard>
        </Box>
        <Confirm
                title="Отклонить заявку?"
                open={!!reject}
                onClose={() => setReject(null)}
                onConfirm={() => reject && action.mutate({ rid: reject.id, decision: 'reject' })}
                busy={action.isPending}
                label="Отклонить заявку">Отклонить заявку от {reject?.senderLogin}?</Confirm>
    </>;
}
