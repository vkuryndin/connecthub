import { Component, type ReactNode } from 'react';
import { Alert, Box, Button, Stack } from '@mui/material';
type Props = {
    children: ReactNode;
};
type State = {
    failed: boolean;
};
/** A route failure must not destroy the shell or render an empty screen. */
export class ErrorBoundary extends Component<Props, State> {
    state: State = { failed: false };
    static getDerivedStateFromError(): State { return { failed: true }; }
    render() {
        if (!this.state.failed)
            return this.props.children;
        return <Box p={2} role="alert">
        <Stack spacing={2} alignItems="flex-start">

            <Alert severity="error">Не удалось отобразить страницу. Попробуйте ещё раз.</Alert>

            <Button variant="outlined" onClick={() => this.setState({ failed: false })}>Повторить</Button>

            <Button onClick={() => window.location.reload()}>Перезагрузить страницу</Button>

        </Stack>
    </Box>;
    }
}
