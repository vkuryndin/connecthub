import { Box, Card, Typography, useTheme } from '@mui/material';
import referral from '../assets/referral.webp';
export function ReferralArtwork({ total }: {
    total?: number;
}) {
    const dark = useTheme().palette.mode === 'dark';
    return <Card sx={{ position: 'relative', overflow: 'hidden', minHeight: 208, bgcolor: dark ? '#292641' : '#e9e3fa' }}>

        <Box
            component="img"
            src={referral}
            alt=""
            width={487}
            height={323}
            decoding="async"
            sx={{ position: 'absolute', inset: 0, width: '100%', height: '100%', objectFit: 'cover',
            objectPosition: 'center', filter: dark ? 'brightness(.72) saturate(.85)' : 'none' }}/>

        <Box sx={{ position: 'absolute', top: 12, right: 12, bgcolor: 'background.paper', borderRadius: 2, px: 2, py: 1.5 }}>

            <Typography color="text.secondary" variant="caption">Всего приглашённых</Typography>

            <Typography variant="h4" color="primary.main" fontWeight={800}>
                {total ?? '—'}
            </Typography>

        </Box>

    </Card>;
}
