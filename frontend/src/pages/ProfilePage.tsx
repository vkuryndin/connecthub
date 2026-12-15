import { useNavigate } from 'react-router-dom';
import { Box, Button, Divider, Stack, Typography } from '@mui/material';
import People from '@mui/icons-material/PeopleOutline';
import Gift from '@mui/icons-material/CardGiftcard';
import Logout from '@mui/icons-material/Logout';
import { useQuery } from '@tanstack/react-query';
import { api, keys } from '../api';
import { useSession } from '../context';
import { ProfileArtwork } from '../visuals/ProfileArtwork';
import { UserAvatar } from '../visuals/Identity';
import { Copy } from '../components/Copy';
import { Failure, Loading } from '../components/Feedback';
import { InfoCard } from '../components/InfoCard';
import { PageTitle } from '../components/PageTitle';
import { UserCell } from '../components/UserCell';
import { useActorId, useProfile, useReferralCode } from '../hooks/user-queries';
import { Metric } from '../features/Metric';
export function ProfilePage() {
    const id = useActorId();
    const profile = useProfile(id);
    const code = useReferralCode(id);
    const friends = useQuery({ queryKey: keys.friends(id, 0, 1), queryFn: ({ signal }) => api.friends(id, 0, 1, signal) });
    const referrals = useQuery({ queryKey: keys.referrals(id, 0, 1), queryFn: ({ signal }) => api.referrals(id, 0, 1, signal) });
    const { logout } = useSession();
    const nav = useNavigate();
    return <>
        <PageTitle title="Мой профиль" subtitle="Информация о вашем аккаунте"/>
        {profile.isPending ? <Loading /> : !profile.data ? <Failure error={profile.error} retry={() => void profile.refetch()}/> : <Stack spacing={3}>
            {profile.isError && <Failure error={profile.error} retry={() => void profile.refetch()}/>}
            <Box display="grid" gridTemplateColumns={{ xs: '1fr', md: 'minmax(0,1.2fr) minmax(0,1fr)' }} gap={2}>

                <InfoCard title="Данные аккаунта">
                    <Stack spacing={1.5} divider={<Divider flexItem/>}>
                        <Stack direction="row" alignItems="center" spacing={2}>
                            <UserAvatar id={id} login={profile.data.login} size={64} eager/>
                            <Box minWidth={0}>
                                <Typography variant="h5" fontWeight={700} sx={{ overflowWrap: 'anywhere' }}>
                                    {profile.data.login}
                                </Typography>
                                <Typography color="text.secondary">Пользователь ConnectHub</Typography>
                            </Box>
                        </Stack>
                        <Stack
                                direction={{ xs: 'column', sm: 'row' }}
                                justifyContent="space-between"
                                alignItems={{ xs: 'flex-start', sm: 'center' }}
                                spacing={1}>
                            <Typography color="text.secondary">ID пользователя</Typography>
                            <Stack direction="row" alignItems="center" minWidth={0} maxWidth="100%">
                                <Typography fontWeight={700} sx={{ overflowWrap: 'anywhere', minWidth: 0 }}>
                                    {id}
                                </Typography>
                                <Copy value={id} label="Копировать ID"/>
                            </Stack>
                        </Stack>
                        <Stack
                                direction={{ xs: 'column', sm: 'row' }}
                                justifyContent="space-between"
                                alignItems={{ xs: 'flex-start', sm: 'center' }}
                                spacing={1}>
                            <Typography color="text.secondary">Реферальный код</Typography>
                            {code.data ? <Stack direction="row" alignItems="center">
                                <Typography fontWeight={700}>
                                    {code.data.referralCode}
                                </Typography>
                                <Copy value={code.data.referralCode}/>
                            </Stack> : code.isError ? <Failure error={code.error} retry={() => void code.refetch()}/> : <Typography>—</Typography>}
                        </Stack>
                    </Stack>
                </InfoCard>

                <ProfileArtwork />

            </Box>
            <InfoCard title="Информация о приглашении">
                {profile.data.inviterId ? <>
                    <Typography color="text.secondary" mb={2}>Вас пригласил пользователь</Typography>
                    <UserCell user={{ id: profile.data.inviterId, login: profile.data.inviterLogin ?? profile.data.inviterId }}/>
                </> : <Typography color="text.secondary">Вы зарегистрировались самостоятельно, без реферального приглашения.</Typography>}
            </InfoCard>
            {[friends, referrals].some(q => q.isError) && <Failure error={friends.error ?? referrals.error} retry={() => { if (friends.isError)
            void friends.refetch(); if (referrals.isError)
            void referrals.refetch(); }}/>}
            <Box display="grid" gridTemplateColumns={{ xs: '1fr', sm: '1fr 1fr' }} gap={2}>
                <Metric title="Друзья" value={friends.data?.total} to="/friends" icon={<People />}/>
                <Metric title="Приглашённые" value={referrals.data?.total} to="/referrals" icon={<Gift />}/>
            </Box>
            <InfoCard title="Управление сеансом">
                <Button
                        variant="outlined"
                        color="error"
                        startIcon={<Logout />}
                        onClick={() => { logout(); nav('/login', { replace: true }); }}>Выйти из аккаунта</Button>
            </InfoCard>
        </Stack>}
    </>;
}
