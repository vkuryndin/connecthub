import { Box, useTheme } from '@mui/material';
import auth from '../assets/auth.webp';
import authSmall from '../assets/auth-small.webp';
export function AuthIllustration() {
    const { palette } = useTheme();
    const dark = palette.mode === 'dark';
    return <Box
        component="img"
        src={auth}
        srcSet={`${authSmall} 480w, ${auth} 790w`}
        sizes="(max-width: 899px) 90vw, (max-width: 1400px) 53vw, 750px"
        alt=""
        width={790}
        height={340}
        decoding="async"
        fetchPriority="high"
        sx={{ display: 'block', width: '100%', height: { xs: 148, sm: 210, md: '100%' },
            position: { md: 'absolute' }, inset: { md: 0 }, objectFit: 'cover', objectPosition: 'left center',
            filter: dark ? 'brightness(.72) saturate(.85)' : 'none',
            maskImage: { xs: 'linear-gradient(to bottom, #000 75%, transparent 100%)', md: 'linear-gradient(to right, #000 65%, transparent 100%)' } }}/>;
}
