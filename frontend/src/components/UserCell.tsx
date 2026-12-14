import { Box, Stack, Typography } from '@mui/material';
import { type User } from '../api';
import { UserAvatar } from '../visuals/Identity';
export function UserCell({ user }: {
    user: User;
}) { return <Stack direction="row" alignItems="center" spacing={1.5}>
        <UserAvatar id={user.id} login={user.login}/>
        <Box minWidth={0}>
            <Typography fontWeight={600} sx={{ overflowWrap: 'anywhere' }}>
                {user.login}
            </Typography>
            <Typography variant="caption" color="text.secondary" sx={{ overflowWrap: 'anywhere' }}>
                {user.id}
            </Typography>
        </Box>
    </Stack>; }
