import { Stack, TextField, Typography } from '@mui/material';
import { referralLink } from '../api';
import { Copy, CopyButton } from '../components/Copy';
import { Failure, Loading } from '../components/Feedback';
import { InfoCard } from '../components/InfoCard';
import { useReferralCode } from '../hooks/user-queries';
export function CodeCard({ id, full = false }: {
    id: string;
    full?: boolean;
}) { const code = useReferralCode(id); return <InfoCard title="Ваш реферальный код">
        {code.isPending ? <Loading /> : !code.data ? <Failure error={code.error} retry={() => void code.refetch()}/> : <Stack spacing={2}>
            {code.isError && <Failure error={code.error} retry={() => void code.refetch()}/>}
            <Stack
                    direction="row"
                    alignItems="center"
                    justifyContent="space-between"
                    sx={{ bgcolor: 'action.hover', borderRadius: 2, p: 1.5 }}>
                <Typography variant="h5" color="primary.main" fontWeight={700} data-testid="referral-code">
                    {code.data.referralCode}
                </Typography>
                <Copy value={code.data.referralCode} label="Копировать код"/>
            </Stack>
            {full && <TextField
                label="Персональная ссылка"
                value={referralLink(code.data.referralCode)}
                slotProps={{ input: { readOnly: true } }}
                fullWidth/>}
            <CopyButton value={referralLink(code.data.referralCode)} label="Копировать ссылку"/>
        </Stack>}
    </InfoCard>; }
