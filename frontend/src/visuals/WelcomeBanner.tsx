import { Box, Button, Typography, useTheme } from '@mui/material';
import { Link as RouterLink } from 'react-router-dom';
import welcome from '../assets/welcome.webp';
import welcomeSmall from '../assets/welcome-small.webp';
export function WelcomeBanner({ login }: {
    login: string;
}) {
    const dark = useTheme().palette.mode === 'dark';
    return <Box data-testid="welcome-banner" sx={{ position: 'relative', isolation: 'isolate', overflow: 'hidden',
            borderRadius: 3, bgcolor: dark ? '#292641' : '#e9e3fa', minHeight: { md: 232 },
            display: 'flex', flexDirection: { xs: 'column', md: 'row' }, alignItems: 'center', mb: 3 }}>

        <Box
            component="img"
            src={welcome}
            srcSet={`${welcomeSmall} 480w, ${welcome} 761w`}
            sizes="(max-width: 899px) 90vw, 55vw"
            alt=""
            width={761}
            height={311}
            decoding="async"
            fetchPriority="high"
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
