import { createContext, useContext, useState, useCallback, useEffect, useMemo, useRef, type ReactNode } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { Alert, Snackbar, ThemeProvider, createTheme, CssBaseline } from '@mui/material';
import { validId } from './utils/format';
const ACTOR = 'connecthub.actor';
const THEME = 'connecthub.theme';
function stored(k: string) {
    try {
        return localStorage.getItem(k);
    }
    catch {
        return null;
    }
}
function save(k: string, v: string | null) {
    try {
        v === null ? localStorage.removeItem(k) : localStorage.setItem(k, v);
    }
    catch { /* session remains available in memory */ }
}
function normalizeActor(value: string | null) { return value && validId(value) ? value : null; }
type Mode = 'light' | 'dark';
type Severity = 'success' | 'error' | 'info';
interface Session {
    actor: string | null;
    login: (id: string) => void;
    logout: () => void;
}
interface ThemeState {
    mode: Mode;
    toggle: () => void;
}
type Notify = (text: string, severity?: Severity) => void;
const SessionContext = createContext<Session | null>(null);
const ThemeStateContext = createContext<ThemeState | null>(null);
const NotificationContext = createContext<Notify | null>(null);
export function useSession() {
    const value = useContext(SessionContext);
    if (!value)
        throw new Error('Session provider missing');
    return value;
}
export function useColorMode() {
    const value = useContext(ThemeStateContext);
    if (!value)
        throw new Error('Theme provider missing');
    return value;
}
export function useNotify() {
    const value = useContext(NotificationContext);
    if (!value)
        throw new Error('Notification provider missing');
    return value;
}
function Notifications({ children, actor }: {
    children: ReactNode;
    actor: string | null;
}) {
    const [notice, setNotice] = useState<{
        text: string;
        severity: Severity;
    } | null>(null);
    const actorRef = useRef(actor);
    actorRef.current = actor;
    const notify = useCallback<Notify>((text, severity = 'success') => { if (actorRef.current === actor) setNotice({ text, severity }); }, [actor]);
    const close = useCallback(() => setNotice(null), []);
    useEffect(close, [actor, close]);
    return <NotificationContext.Provider value={notify}>

        {children}

        <Snackbar
                open={!!notice}
                autoHideDuration={5500}
                onClose={close}
                anchorOrigin={{ vertical: 'bottom', horizontal: 'center' }}>

            {notice ? <Alert severity={notice.severity} onClose={close}>
                {notice.text}
            </Alert> : undefined}

        </Snackbar>

    </NotificationContext.Provider>;
}
function ColorModeProvider({ children }: {
    children: ReactNode;
}) {
    const [mode, setMode] = useState<Mode>(() => stored(THEME) === 'dark' ? 'dark' : 'light');
    const toggle = useCallback(() => setMode(m => m === 'light' ? 'dark' : 'light'), []);
    useEffect(() => { save(THEME, mode); }, [mode]);
    const state = useMemo(() => ({ mode, toggle }), [mode, toggle]);
    const theme = useMemo(() => createTheme({
        palette: { mode, primary: { main: mode === 'light' ? '#4f46e5' : '#a5b4fc' },
            background: { default: mode === 'light' ? '#f5f7fb' : '#111827', paper: mode === 'light' ? '#fff' : '#1b2433' } },
        shape: { borderRadius: 12 },
        typography: { fontFamily: 'Inter, system-ui, -apple-system, sans-serif', button: { textTransform: 'none', fontWeight: 600 } },
        components: {
            MuiCard: { defaultProps: { variant: 'outlined' } },
            MuiButton: { defaultProps: { disableElevation: true }, styleOverrides: { root: { '@media (pointer: coarse)': { minHeight: 44 } } } },
            MuiIconButton: { styleOverrides: { root: { '@media (pointer: coarse)': { minHeight: 44, minWidth: 44 } } } },
            MuiPaper: { styleOverrides: { root: { backgroundImage: 'none' } } },
            MuiCssBaseline: { styleOverrides: {
                    '@media (prefers-reduced-motion: reduce)': {
                        '*, *::before, *::after': { scrollBehavior: 'auto !important', transitionDuration: '0.01ms !important', animationDuration: '0.01ms !important', animationIterationCount: '1 !important' },
                    },
                } },
        },
    }), [mode]);
    return <ThemeStateContext.Provider value={state}>

        <ThemeProvider theme={theme}>
            <CssBaseline />
            {children}
        </ThemeProvider>

    </ThemeStateContext.Provider>;
}
export function SessionProvider({ children }: {
    children: ReactNode;
}) {
    const client = useQueryClient();
    const [actor, setActor] = useState(() => normalizeActor(stored(ACTOR)));
    const login = useCallback((id: string) => {
        client.clear();
        save(ACTOR, id);
        setActor(id);
    }, [client]);
    const logout = useCallback(() => {
        client.clear();
        save(ACTOR, null);
        setActor(null);
    }, [client]);
    useEffect(() => {
        function onStorage(event: StorageEvent) {
            if (event.key !== ACTOR && event.key !== null)
                return;
            const next = normalizeActor(stored(ACTOR));
            if (next === actor)
                return;
            client.clear();
            setActor(next);
        }
        window.addEventListener('storage', onStorage);
        return () => window.removeEventListener('storage', onStorage);
    }, [actor, client]);
    const session = useMemo(() => ({ actor, login, logout }), [actor, login, logout]);
    return <SessionContext.Provider value={session}>

        <ColorModeProvider>
            <Notifications actor={actor}>
                {children}
            </Notifications>
        </ColorModeProvider>

    </SessionContext.Provider>;
}
