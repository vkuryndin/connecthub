import { Alert, Box, Button, CircularProgress } from '@mui/material';
import { errorText } from '../api';
export function Loading() { return <Box display="flex" justifyContent="center" p={5} role="status" aria-label="Загрузка">
        <CircularProgress size={30}/>
    </Box>; }
export function Failure({ error, retry }: {
    error: unknown;
    retry?: () => void;
}) { return <Alert severity="error" action={retry ? <Button color="inherit" size="small" onClick={retry}>Повторить</Button> : undefined}>
        {errorText(error)}
    </Alert>; }
