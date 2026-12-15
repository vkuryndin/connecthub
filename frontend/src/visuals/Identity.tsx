import { useState } from 'react';
import { Box } from '@mui/material';
import { avatarIndex } from '../avatar-index';
import mark from '../assets/connecthub-mark.svg';
const avatars = Object.entries(import.meta.glob<string>('../assets/avatars/*.webp', {
    eager: true, query: '?url', import: 'default',
})).sort(([a], [b]) => a.localeCompare(b)).map(([, url]) => url);
export function BrandMark({ size = 36 }: {
    size?: number;
}) {
    return <Box component="img" src={mark} alt="" width={size} height={size} sx={{ display: 'block', flexShrink: 0 }}/>;
}
export function UserAvatar({ id, login, size = 36, eager = false }: {
    id: string;
    login: string;
    size?: number;
    eager?: boolean;
}) {
    const src = avatars[avatarIndex(id)];
    const [failed, setFailed] = useState<string | null>(null);
    return <Box
            aria-hidden="true"
            data-testid="user-avatar"
            sx={{ position: 'relative', flexShrink: 0,
            width: size, height: size, display: 'grid', placeItems: 'center', borderRadius: '50%',
            overflow: 'hidden', bgcolor: 'primary.main', color: 'primary.contrastText', fontWeight: 600,
            fontSize: size * .44 }}>

        {Array.from(login)[0]?.toUpperCase() || '?'}

        {src && failed !== src && <Box
            component="img"
            key={src}
            src={src}
            alt=""
            width={size}
            height={size}
            loading={eager ? 'eager' : 'lazy'}
            decoding="async"
            onError={() => setFailed(src)}
            sx={{ position: 'absolute', inset: 0, width: '100%', height: '100%', objectFit: 'cover' }}/>}

    </Box>;
}
