import { Box, useTheme } from '@mui/material';
import searchEmpty from '../assets/search-empty.webp';
export function EmptyIllustration() {
    return <SearchEmptyIllustration />;
}
export function SearchEmptyIllustration() {
    const dark = useTheme().palette.mode === 'dark';
    return <Box
        component="img"
        src={searchEmpty}
        alt=""
        width={540}
        height={414}
        loading="lazy"
        decoding="async"
        sx={{ display: 'block', width: 'min(100%, 210px)', height: 'auto', mx: 'auto', mb: 2, borderRadius: 3,
            filter: dark ? 'brightness(.72) saturate(.85)' : 'none' }}/>;
}
