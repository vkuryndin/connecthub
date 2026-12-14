import { Box, Card, useTheme } from '@mui/material';
import profile from '../assets/profile.webp';
export function ProfileArtwork() {
    const dark = useTheme().palette.mode === 'dark';
    return <Card sx={{ position: 'relative', overflow: 'hidden', minHeight: 208, bgcolor: dark ? '#292641' : '#e9e3fa' }}>

        <Box
            component="img"
            data-testid="profile-artwork"
            src={profile}
            alt=""
            width={789}
            height={321}
            loading="lazy"
            decoding="async"
            sx={{ position: 'absolute', inset: 0, width: '100%', height: '100%', objectFit: 'cover',
            objectPosition: 'center', filter: dark ? 'brightness(.72) saturate(.85)' : 'none' }}/>

    </Card>;
}
