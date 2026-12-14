import { useState } from 'react';
import { Box, Button, Card, Typography, useTheme } from '@mui/material';
import { Link as RouterLink } from 'react-router-dom';
import { avatarIndex } from './avatar-index';
import mark from './assets/connecthub-mark.svg';
import auth from './assets/auth.webp';
import authSmall from './assets/auth-small.webp';
import welcome from './assets/welcome.webp';
import welcomeSmall from './assets/welcome-small.webp';
import referral from './assets/referral.webp';
import empty from './assets/empty.webp';
import searchEmpty from './assets/search-empty.webp';
import profile from './assets/profile.webp';

const avatars = Object.entries(import.meta.glob<string>('./assets/avatars/*.webp', {
    eager: true, query: '?url', import: 'default',
})).sort(([a], [b]) => a.localeCompare(b)).map(([, url]) => url);

export function BrandMark({ size = 36 }: { size?: number }) {
    return <Box component="img" src={mark} alt="" width={size} height={size}
        sx={{ display: 'block', flexShrink: 0 }}/>;
}

export function UserAvatar({ id, login, size = 36, eager = false }: {
    id: string; login: string; size?: number; eager?: boolean;
}) {
    const src = avatars[avatarIndex(id)];
    const [failed, setFailed] = useState<string | null>(null);
    return <Box aria-hidden="true" data-testid="user-avatar" sx={{ position: 'relative', flexShrink: 0,
        width: size, height: size, display: 'grid', placeItems: 'center', borderRadius: '50%',
        overflow: 'hidden', bgcolor: 'primary.main', color: 'primary.contrastText', fontWeight: 600,
        fontSize: size * .44 }}>
        {Array.from(login)[0]?.toUpperCase() || '?'}
        {src && failed !== src && <Box component="img" key={src} src={src} alt="" width={size} height={size}
            loading={eager ? 'eager' : 'lazy'} decoding="async" onError={() => setFailed(src)}
            sx={{ position: 'absolute', inset: 0, width: '100%', height: '100%', objectFit: 'cover' }}/>}
    </Box>;
}

export function AuthIllustration() {
    const { palette } = useTheme();
    const dark = palette.mode === 'dark';
    return <Box component="img" src={auth} srcSet={`${authSmall} 480w, ${auth} 790w`}
        sizes="(max-width: 899px) 90vw, (max-width: 1400px) 53vw, 750px"
        alt="" width={790} height={340} decoding="async" fetchPriority="high"
        sx={{ display: 'block', width: '100%', height: { xs: 148, sm: 210, md: '100%' },
            position: { md: 'absolute' }, inset: { md: 0 }, objectFit: 'cover', objectPosition: 'left center',
            filter: dark ? 'brightness(.72) saturate(.85)' : 'none',
            maskImage: { xs: 'linear-gradient(to bottom, #000 75%, transparent 100%)', md: 'linear-gradient(to right, #000 65%, transparent 100%)' } }}/>;
}

export function WelcomeBanner({ login }: { login: string }) {
    const dark = useTheme().palette.mode === 'dark';
    return <Box data-testid="welcome-banner" sx={{ position: 'relative', isolation: 'isolate', overflow: 'hidden',
        borderRadius: 3, bgcolor: dark ? '#292641' : '#e9e3fa', minHeight: { md: 232 },
        display: 'flex', flexDirection: { xs: 'column', md: 'row' }, alignItems: 'center', mb: 3 }}>
        <Box component="img" src={welcome} srcSet={`${welcomeSmall} 480w, ${welcome} 761w`}
            sizes="(max-width: 899px) 90vw, 55vw" alt="" width={761} height={311} decoding="async" fetchPriority="high"
            sx={{ display: 'block', width: { xs: '100%', md: '62%' }, height: { xs: 160, sm: 205, md: '100%' },
                position: { md: 'absolute' }, left: 0, top: 0, objectFit: 'cover', objectPosition: 'left center',
                filter: dark ? 'brightness(.72) saturate(.85)' : 'none',
                maskImage: { xs: 'linear-gradient(to bottom, #000 65%, transparent 100%)', md: 'linear-gradient(to right, #000 46%, transparent 100%)' } }}/>
        <Box sx={{ zIndex: 1, minWidth: 0, width: { xs: '100%', md: '48%' }, ml: { md: '52%' }, p: { xs: 3, md: 4 },
            pt: { xs: 0, md: 4 }, color: dark ? '#f0edff' : '#292447' }}>
            <Typography variant="h5" component="h2" fontWeight={800} sx={{ overflowWrap: 'anywhere' }}>Добро пожаловать, {login}!</Typography>
            <Typography sx={{ mt: 1, mb: 2 }}>Новые знакомства начинаются здесь.</Typography>
            <Button variant="contained" component={RouterLink} to="/referrals">Пригласить друзей</Button>
        </Box>
    </Box>;
}

export function ReferralArtwork({ total }: { total?: number }) {
    const dark = useTheme().palette.mode === 'dark';
    return <Card sx={{ position: 'relative', overflow: 'hidden', minHeight: 208, bgcolor: dark ? '#292641' : '#e9e3fa' }}>
        <Box component="img" src={referral} alt="" width={487} height={323} decoding="async"
            sx={{ position: 'absolute', inset: 0, width: '100%', height: '100%', objectFit: 'cover',
                objectPosition: 'center', filter: dark ? 'brightness(.72) saturate(.85)' : 'none' }}/>
        <Box sx={{ position: 'absolute', top: 12, right: 12, bgcolor: 'background.paper', borderRadius: 2, px: 2, py: 1.5 }}>
            <Typography color="text.secondary" variant="caption">Всего приглашённых</Typography>
            <Typography variant="h4" color="primary.main" fontWeight={800}>{total ?? '—'}</Typography>
        </Box>
    </Card>;
}

export function EmptyIllustration() {
    const dark = useTheme().palette.mode === 'dark';
    return <Box component="img" src={empty} alt="" width={487} height={334} loading="lazy" decoding="async"
        sx={{ display: 'block', width: 'min(100%, 210px)', height: 'auto', mx: 'auto', mb: 2, borderRadius: 3,
            filter: dark ? 'brightness(.72) saturate(.85)' : 'none' }}/>;
}

export function SearchEmptyIllustration() {
    const dark = useTheme().palette.mode === 'dark';
    return <Box component="img" src={searchEmpty} alt="" width={540} height={414} loading="lazy" decoding="async"
        sx={{ display: 'block', width: 'min(100%, 210px)', height: 'auto', mx: 'auto', mb: 2, borderRadius: 3,
            filter: dark ? 'brightness(.72) saturate(.85)' : 'none' }}/>;
}

export function ProfileArtwork() {
    const dark = useTheme().palette.mode === 'dark';
    return <Card sx={{ position: 'relative', overflow: 'hidden', minHeight: 208, bgcolor: dark ? '#292641' : '#e9e3fa' }}>
        <Box component="img" data-testid="profile-artwork" src={profile} alt="" width={789} height={321}
            loading="lazy" decoding="async" sx={{ position: 'absolute', inset: 0, width: '100%', height: '100%', objectFit: 'cover',
                objectPosition: 'center', filter: dark ? 'brightness(.72) saturate(.85)' : 'none' }}/>
    </Card>;
}
