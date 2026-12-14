import { createContext, useContext, useState, useCallback, useMemo, type ReactNode } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { Alert, Snackbar, ThemeProvider, createTheme, CssBaseline } from '@mui/material';
const ACTOR = 'connecthub.actor';
const THEME = 'connecthub.theme';
function stored(k: string) { try {
    return localStorage.getItem(k);
}
catch {
    return null;
} }
function save(k: string, v: string | null) { try {
    v === null ? localStorage.removeItem(k) : localStorage.setItem(k, v);
}
catch { /* session remains available in memory */ } }
interface Session {
    actor: string | null;
    login: (id: string) => void;
    logout: () => void;
    mode: 'light' | 'dark';
    toggle: () => void;
    notify: (text: string, severity?: 'success' | 'error' | 'info') => void;
}
const SessionContext = createContext<Session | null>(null);
export function useSession() { const value = useContext(SessionContext); if (!value)
    throw new Error('Session provider missing'); return value; }
export function SessionProvider({ children }: {
    children: ReactNode;
}) {
    const client = useQueryClient();
    const [actor, setActor] = useState<string | null>(() => stored(ACTOR));
    const [mode, setMode] = useState<'light' | 'dark'>(() => stored(THEME) === 'dark' ? 'dark' : 'light');
    const [notice, setNotice] = useState<{
        text: string;
        severity: 'success' | 'error' | 'info';
    } | null>(null);
    const login = useCallback((id: string) => { client.clear(); save(ACTOR, id); setActor(id); }, [client]);
    const logout = useCallback(() => { client.clear(); save(ACTOR, null); setActor(null); }, [client]);
    const toggle = useCallback(() => setMode(m => { const next = m === 'light' ? 'dark' : 'light'; save(THEME, next); return next; }), []);
    const notify = useCallback((text: string, severity: 'success' | 'error' | 'info' = 'success') => setNotice({ text, severity }), []);
    const theme = useMemo(() => createTheme({ palette: { mode, primary: { main: mode === 'light' ? '#4f46e5' : '#a5b4fc' }, background: { default: mode === 'light' ? '#f5f7fb' : '#111827', paper: mode === 'light' ? '#fff' : '#1b2433' } }, shape: { borderRadius: 12 }, typography: { fontFamily: 'Inter, system-ui, -apple-system, sans-serif', button: { textTransform: 'none', fontWeight: 600 } }, components: { MuiCard: { defaultProps: { variant: 'outlined' } }, MuiButton: { defaultProps: { disableElevation: true } }, MuiPaper: { styleOverrides: { root: { backgroundImage: 'none' } } } } }), [mode]);
    return <SessionContext.Provider value={{ actor, login, logout, mode, toggle, notify }}><ThemeProvider theme={theme}><CssBaseline />{children}<Snackbar open={!!notice} autoHideDuration={5500} onClose={() => setNotice(null)} anchorOrigin={{ vertical: 'bottom', horizontal: 'center' }}>{notice ? <Alert severity={notice.severity} onClose={() => setNotice(null)}>{notice.text}</Alert> : undefined}</Snackbar></ThemeProvider></SessionContext.Provider>;
}
