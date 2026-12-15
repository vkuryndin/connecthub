import { useEffect, useState, type FormEvent } from 'react';
import { useNavigate, useSearchParams, Link as RouterLink } from 'react-router-dom';
import { Alert, Box, Button, Card, CardContent, Dialog, DialogTitle, DialogContent, DialogActions, Divider, Link, Stack, TextField, Typography } from '@mui/material';
import { AuthIllustration } from './visuals/AuthIllustration';
import { BrandMark } from './visuals/Identity';
import { api, errorText, validLogin, validReferral, type Registered, type User } from './api';
import { loginCandidates } from './api/login-candidates';
import { useSession } from './context';
import { Copy } from './components/Copy';
function AuthCard({ title, subtitle, children }: {
    title: string;
    subtitle: string;
    children: React.ReactNode;
}) { return <Box minHeight="calc(100dvh - 64px)" display="flex" alignItems="center" justifyContent="center" p={{ xs: 2, md: 4 }}>
        <Box sx={{ width: '100%', maxWidth: 1320, display: 'grid', gridTemplateColumns: { xs: 'minmax(0,1fr)', md: 'minmax(0,1.3fr) minmax(340px,1fr)' }, alignItems: 'stretch', overflow: 'hidden', borderRadius: 4, bgcolor: t => t.palette.mode === 'dark' ? '#292641' : '#e9e3fa' }}>
            <Box sx={{ position: 'relative', minHeight: { md: 520 }, overflow: 'hidden' }}>
                <AuthIllustration />
            </Box>
            <Box sx={{ display: 'flex', alignItems: 'center', justifyContent: 'center', p: { xs: 1.5, sm: 3, md: 4 } }}>
                <Card sx={{ maxWidth: 460, width: '100%', boxShadow: 2 }}>
                    <CardContent sx={{ p: { xs: 2, sm: 5 } }}>
                        <Stack spacing={3}>
                            <Stack alignItems="center" spacing={1}>
                                <Box sx={{ p: 1.5, borderRadius: 3, bgcolor: 'action.selected', color: 'primary.main' }}>
                                    <BrandMark size={44}/>
                                </Box>
                                <Typography variant="h5" component="h1" fontWeight={700}>
                                    {title}
                                </Typography>
                                <Typography color="text.secondary" textAlign="center">
                                    {subtitle}
                                </Typography>
                            </Stack>
                            {children}
                        </Stack>
                    </CardContent>
                </Card>
            </Box>
        </Box>
    </Box>; }
export function Login() {
    const { login } = useSession();
    const navigate = useNavigate();
    const [name, setName] = useState('');
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState('');
    const [candidates, setCandidates] = useState<User[]>([]);
    function enter(id: string) {
        login(id);
        navigate('/', { replace: true });
    }
    async function submit(e: FormEvent) {
        e.preventDefault();
        if (busy)
            return;
        setError('');
        setCandidates([]);
        if (!validLogin(name)) {
            setError('Укажите логин или ID: от 1 до 255 символов, без управляющих символов.');
            return;
        }
        setBusy(true);
        try {
            const matches = await loginCandidates(name);
            if (matches.length === 0) setError('Пользователь не найден. Проверьте логин или ID.');
            else if (matches.length === 1) enter(matches[0].id);
            else setCandidates(matches);
        }
        catch (err) {
            setError(errorText(err));
        }
        finally {
            setBusy(false);
        }
    }
    return <AuthCard title="Вход в ConnectHub" subtitle="Друзья и реферальные приглашения">
        <Box component="form" onSubmit={submit}>
            <Stack spacing={2}>
                {error && <Alert severity="error">
                    {error}
                </Alert>}
                <TextField
                    required
                    label="Логин или ID"
                    value={name}
                    onChange={e => { setName(e.target.value); setCandidates([]); setError(''); }}
                    placeholder="Например, user1 или U1"
                    autoFocus
                    autoComplete="username"
                    disabled={busy}/>
                <Button type="submit" variant="contained" size="large" disabled={busy}>
                    {busy ? 'Проверка…' : 'Войти'}
                </Button>
                {candidates.length > 1 && <Stack spacing={1}>
                    <Alert severity="info">Логин и ID совпадают у разных пользователей. Выберите аккаунт.</Alert>
                    {candidates.map((user, index) => <Button
                        key={user.id}
                        variant="outlined"
                        disabled={busy}
                        onClick={() => enter(user.id)}
                        sx={{ overflowWrap: 'anywhere', display: 'block', whiteSpace: 'normal' }}>
                        {index === 0 ? 'По логину' : 'По ID'}: {user.login} ({user.id})
                    </Button>)}
                </Stack>}
            </Stack>
        </Box>
        <Divider />
        <Typography textAlign="center">Ещё нет аккаунта? <Link component={RouterLink} to="/register">Зарегистрироваться</Link></Typography>
        <Alert severity="info">Учебный режим: вход по логину или ID без пароля.</Alert>
    </AuthCard>;
}
export function Register() {
    const [params] = useSearchParams();
    const urlRef = params.get('ref') ?? '';
    const [ref, setRef] = useState(urlRef);
    const [refCheck, setRefCheck] = useState<{ code: string; status: 'checking' | 'valid' | 'invalid' | 'error' } | null>(null);
    const [refAttempt, setRefAttempt] = useState(0);
    useEffect(() => { setRef(urlRef); setRefCheck(null); setRefAttempt(v => v + 1); }, [urlRef]);
    useEffect(() => {
        if (!ref || !validReferral(ref)) return;
        const controller = new AbortController();
        setRefCheck({ code: ref, status: 'checking' });
        const timer = window.setTimeout(async () => {
            try {
                const result = await api.validateReferral(ref, controller.signal);
                if (!controller.signal.aborted) setRefCheck({ code: ref, status: result.valid ? 'valid' : 'invalid' });
            } catch {
                if (!controller.signal.aborted) setRefCheck({ code: ref, status: 'error' });
            }
        }, 300);
        return () => { window.clearTimeout(timer); controller.abort(); };
    }, [ref, refAttempt]);
    const refStatus = !ref ? 'empty' : !validReferral(ref) ? 'format'
        : refCheck?.code === ref ? refCheck.status : 'checking';
    const refMessages = {
        empty: 'Регистрация без приглашения',
        format: 'Некорректный реферальный код.',
        checking: 'Проверяем реферальный код…',
        valid: 'Реферальный код действителен.',
        invalid: 'Некорректный реферальный код.',
        error: 'Не удалось проверить реферальный код.'
    };
    const canRegister = refStatus === 'empty' || refStatus === 'valid';
    const [name, setName] = useState('');
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState('');
    const [registered, setRegistered] = useState<Registered | null>(null);
    const { login } = useSession();
    const navigate = useNavigate();
    async function submit(e: FormEvent) {
        e.preventDefault();
        if (busy || registered || !canRegister)
            return;
        setError('');
        if (!validLogin(name)) {
            setError('Укажите логин: от 1 до 255 символов, без управляющих символов.');
            return;
        }
        setBusy(true);
        try {
            setRegistered(await api.register(name, ref || undefined));
        }
        catch (err) {
            setError(errorText(err));
        }
        finally {
            setBusy(false);
        }
    }
    function complete() {
        if (registered) {
            login(registered.id);
            navigate('/', { replace: true });
        }
    }
    return <AuthCard title="Создать аккаунт" subtitle="Присоединяйтесь к ConnectHub">
        <Box component="form" onSubmit={submit}>
            <Stack spacing={2}>
                {error && <Alert severity="error">
                    {error}
                </Alert>}
                <TextField
                    required
                    label="Логин"
                    value={name}
                    onChange={e => setName(e.target.value)}
                    disabled={busy || !!registered}
                    autoComplete="off"
                    autoFocus/>
                <TextField
                    label="Реферальный код"
                    value={ref}
                    onChange={e => { setRef(e.target.value); setRefCheck(null); setError(''); }}
                    disabled={busy || !!registered}
                    error={refStatus === 'format' || refStatus === 'invalid' || refStatus === 'error'}
                    helperText={<span role="status">{refMessages[refStatus]}</span>}
                    slotProps={{ formHelperText: { sx: refStatus === 'valid' ? { color: 'success.main' } : undefined } }}
                    autoComplete="off"/>
                {refStatus === 'error' && <Button onClick={() => { setRefCheck(null); setRefAttempt(v => v + 1); }} disabled={busy}>Повторить проверку</Button>}
                <Button variant="contained" type="submit" size="large" disabled={busy || !!registered || !canRegister}>
                    {busy ? 'Регистрация…' : 'Зарегистрироваться'}
                </Button>
            </Stack>
        </Box>
        <Divider />
        <Typography textAlign="center">Уже есть аккаунт? <Link component={RouterLink} to="/login">Войти</Link></Typography>
        <Dialog open={!!registered} disableEscapeKeyDown fullWidth maxWidth="xs"
            slotProps={{ paper: { sx: { '&:focus': { outline: 'none' } } } }}>
            <DialogTitle>Аккаунт создан!</DialogTitle>
            <DialogContent>
                <Stack spacing={2}>
                    <Typography sx={{ overflowWrap: 'anywhere' }}>Добро пожаловать, {name}! Для последующего входа используйте свой логин или ID.</Typography>
                    {registered && <>
                        <Stack direction="row" alignItems="center" justifyContent="space-between">
                            <Box>
                                <Typography variant="caption">Ваш идентификатор</Typography>
                                <Typography data-testid="registered-id" fontWeight={700} sx={{ overflowWrap: 'anywhere' }}>
                                    {registered.id}
                                </Typography>
                            </Box>
                            <Copy value={registered.id}/>
                        </Stack>
                        <Divider />
                        <Stack direction="row" alignItems="center" justifyContent="space-between">
                            <Box>
                                <Typography variant="caption">Ваш реферальный код</Typography>
                                <Typography data-testid="registered-code" fontWeight={700}>
                                    {registered.referralCode}
                                </Typography>
                            </Box>
                            <Copy value={registered.referralCode}/>
                        </Stack>
                    </>}
                </Stack>
            </DialogContent>
            <DialogActions>
                <Button variant="contained" autoFocus onClick={complete}
                    sx={{ '&.Mui-focusVisible': { outline: '2px solid', outlineColor: 'primary.main', outlineOffset: 2 } }}>Перейти на главную</Button>
            </DialogActions>
        </Dialog>
    </AuthCard>;
}
