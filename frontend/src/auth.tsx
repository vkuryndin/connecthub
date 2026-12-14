import { useEffect, useState, type FormEvent } from 'react';
import { useNavigate, useSearchParams, Link as RouterLink } from 'react-router-dom';
import { Alert, Box, Button, Card, CardContent, Dialog, DialogTitle, DialogContent, DialogActions, Divider, Link, Stack, TextField, Typography } from '@mui/material';
import { AuthIllustration } from './visuals/AuthIllustration';
import { BrandMark } from './visuals/Identity';
import { api, errorText, validLogin, validReferral, type Registered } from './api';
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
    async function submit(e: FormEvent) {
        e.preventDefault();
        if (busy)
            return;
        setError('');
        if (!validLogin(name)) {
            setError('Укажите логин: от 1 до 255 символов, без управляющих символов.');
            return;
        }
        setBusy(true);
        try {
            const profile = await api.login(name);
            login(profile.id);
            navigate('/', { replace: true });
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
                    label="Логин"
                    value={name}
                    onChange={e => setName(e.target.value)}
                    placeholder="Например, user1"
                    autoFocus
                    autoComplete="username"
                    disabled={busy}/>
                <Button type="submit" variant="contained" size="large" disabled={busy}>
                    {busy ? 'Проверка…' : 'Войти'}
                </Button>
            </Stack>
        </Box>
        <Divider />
        <Typography textAlign="center">Ещё нет аккаунта? <Link component={RouterLink} to="/register">Зарегистрироваться</Link></Typography>
        <Alert severity="info">Учебный режим: вход по логину без пароля.</Alert>
    </AuthCard>;
}
export function Register() {
    const [params] = useSearchParams();
    const urlRef = params.get('ref') ?? '';
    const [ref, setRef] = useState(urlRef);
    useEffect(() => setRef(urlRef), [urlRef]);
    const [name, setName] = useState('');
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState('');
    const [registered, setRegistered] = useState<Registered | null>(null);
    const { login } = useSession();
    const navigate = useNavigate();
    async function submit(e: FormEvent) {
        e.preventDefault();
        if (busy || registered)
            return;
        setError('');
        if (!validLogin(name)) {
            setError('Укажите логин: от 1 до 255 символов, без управляющих символов.');
            return;
        }
        if (ref !== '' && !validReferral(ref)) {
            setError('Реферальный код должен содержать 8 заглавных латинских букв или цифр.');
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
                    onChange={e => setRef(e.target.value)}
                    disabled={busy || !!registered}
                    helperText="Необязательное поле"
                    autoComplete="off"/>
                <Button variant="contained" type="submit" size="large" disabled={busy || !!registered}>
                    {busy ? 'Регистрация…' : 'Зарегистрироваться'}
                </Button>
            </Stack>
        </Box>
        <Divider />
        <Typography textAlign="center">Уже есть аккаунт? <Link component={RouterLink} to="/login">Войти</Link></Typography>
        <Dialog open={!!registered} disableEscapeKeyDown fullWidth maxWidth="xs">
            <DialogTitle>Аккаунт создан!</DialogTitle>
            <DialogContent>
                <Stack spacing={2}>
                    <Typography sx={{ overflowWrap: 'anywhere' }}>Добро пожаловать, {name}! Для последующего входа используйте свой логин.</Typography>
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
                <Button variant="contained" onClick={complete}>Перейти на главную</Button>
            </DialogActions>
        </Dialog>
    </AuthCard>;
}
