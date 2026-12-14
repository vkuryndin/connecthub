import { Box, useTheme } from '@mui/material';
import empty from '../assets/empty.webp';
import searchEmpty from '../assets/search-empty.webp';
export function EmptyIllustration() {
    const dark = useTheme().palette.mode === 'dark';
    return <Box
        component="img"
        src={empty}
        alt=""
        width={487}
        height={334}
        loading="lazy"
        decoding="async"
        sx={{ display: 'block', width: 'min(100%, 210px)', height: 'auto', mx: 'auto', mb: 2, borderRadius: 3,
            filter: dark ? 'brightness(.72) saturate(.85)' : 'none' }}/>;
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
