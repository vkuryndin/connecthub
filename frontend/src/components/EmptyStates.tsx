import { type ReactNode } from 'react';
import { Box, Typography } from '@mui/material';
import { EmptyIllustration, SearchEmptyIllustration } from '../visuals/EmptyIllustrations';
export function Empty({ title, detail, action, illustrated = true }: {
    title: string;
    detail?: string;
    action?: ReactNode;
    illustrated?: boolean;
}) { return <Box textAlign="center" py={4} px={2}>
        {illustrated && <EmptyIllustration />}
        <Typography variant="h6">
            {title}
        </Typography>
        {detail && <Typography color="text.secondary" mt={1} mb={2}>
            {detail}
        </Typography>}
        {action}
    </Box>; }
export function SearchEmpty() {
    return <Box textAlign="center" py={4} px={2}>

        <SearchEmptyIllustration />

        <Typography variant="h6">Ничего не найдено</Typography>

        <Typography color="text.secondary" mt={1}>Попробуйте изменить поисковый запрос или очистить поле поиска.</Typography>

    </Box>;
}
