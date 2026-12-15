import { useEffect, useState } from 'react';
import { Outlet, Link as RouterLink, useLocation, useNavigate } from 'react-router-dom';
import { AppBar, Box, Button, Drawer, IconButton, List, ListItemButton, ListItemIcon, ListItemText, Menu, MenuItem, Stack, Toolbar, Typography, useMediaQuery, useTheme } from '@mui/material';
import { BrandMark, UserAvatar } from '../visuals/Identity';
import DarkMode from '@mui/icons-material/DarkModeOutlined';
import LightMode from '@mui/icons-material/LightModeOutlined';
import Dashboard from '@mui/icons-material/DashboardOutlined';
import People from '@mui/icons-material/PeopleOutline';
import PersonAdd from '@mui/icons-material/PersonAddAlt1Outlined';
import Gift from '@mui/icons-material/CardGiftcardOutlined';
import Person from '@mui/icons-material/PersonOutline';
import Info from '@mui/icons-material/InfoOutlined';
import Logout from '@mui/icons-material/Logout';
import MenuIcon from '@mui/icons-material/Menu';
import ArrowDropDown from '@mui/icons-material/ArrowDropDown';
import { useQuery } from '@tanstack/react-query';
import { ApiError, api, keys } from '../api';
import { useSession } from '../context';
import { Failure, Loading } from '../components/Feedback';
import { useColorMode } from '../context';
import { ErrorBoundary } from '../components/ErrorBoundary';
import { Suspense } from 'react';
const links = [{ title: 'Главная', path: '/', icon: <Dashboard /> }, { title: 'Мои друзья', path: '/friends', icon: <People /> }, { title: 'Заявки в друзья', path: '/requests', icon: <PersonAdd /> }, { title: 'Мои приглашения', path: '/referrals', icon: <Gift /> }, { title: 'Мой профиль', path: '/profile', icon: <Person /> }];
const drawerWidth = 245;
export function Shell() {
    const { actor, logout } = useSession();
    const { mode, toggle } = useColorMode();
    const nav = useNavigate();
    const loc = useLocation();
    const theme = useTheme();
    const desktop = useMediaQuery(theme.breakpoints.up('lg'));
    const [mobile, setMobile] = useState(false);
    const [anchor, setAnchor] = useState<HTMLElement | null>(null);
    useEffect(() => { setMobile(false); setAnchor(null); }, [actor, desktop]);
    const onAuth = loc.pathname === '/login' || loc.pathname === '/register' || loc.pathname === '/join';
    const privateShell = !!actor && !onAuth;
    const profile = useQuery({ queryKey: keys.me(actor ?? ''), queryFn: ({ signal }) => api.me(actor!, signal), enabled: privateShell });
    const incoming = useQuery({ queryKey: keys.incoming(actor ?? '', 0, 5), queryFn: ({ signal }) => api.incoming(actor!, 0, 5, signal), enabled: privateShell && !!profile.data });
    useEffect(() => {
        if (profile.error instanceof ApiError && profile.error.status === 401) {
            logout();
            nav('/login', { replace: true });
        }
    }, [profile.error, logout, nav]);
    function exit() { setAnchor(null); logout(); nav('/login', { replace: true }); }
    const content = <ErrorBoundary key={`${actor ?? 'guest'}:${loc.pathname}`}>
        <Suspense fallback={<Loading />}>
            <Outlet />
        </Suspense>
    </ErrorBoundary>;
    const menu = <Box height="100%" display="flex" flexDirection="column" p={1.5}>
        <List sx={{ pt: 1 }}>
            {links.map(l => <ListItemButton
                    key={l.path}
                    component={RouterLink}
                    to={l.path}
                    selected={loc.pathname === l.path}
                    aria-current={loc.pathname === l.path ? 'page' : undefined}
                    onClick={() => setMobile(false)}
                    sx={{ borderRadius: 2, mb: .5, '&.Mui-selected': { color: 'primary.main' } }}>
                <ListItemIcon sx={{ minWidth: 36, color: 'inherit' }}>
                    {l.icon}
                </ListItemIcon>
                <ListItemText primary={l.title} slotProps={{ primary: { fontSize: 14, fontWeight: loc.pathname === l.path ? 700 : 500 } }}/>
                {l.path === '/requests' && !!incoming.data?.total && <Typography color="primary.main" fontWeight={700} ml={1}>
                    {incoming.data.total}
                </Typography>}
            </ListItemButton>)}
        </List>
        <Box flex={1}/>
        <List>
            <ListItemButton
                    component={RouterLink}
                    to="/about"
                    selected={loc.pathname === '/about'}
                    aria-current={loc.pathname === '/about' ? 'page' : undefined}
                    onClick={() => setMobile(false)}
                    sx={{ borderRadius: 2 }}>
                <ListItemIcon sx={{ minWidth: 36 }}>
                    <Info />
                </ListItemIcon>
                <ListItemText primary="О сервисе"/>
            </ListItemButton>
            <ListItemButton onClick={exit} sx={{ borderRadius: 2 }}>
                <ListItemIcon sx={{ minWidth: 36 }}>
                    <Logout />
                </ListItemIcon>
                <ListItemText primary="Выйти"/>
            </ListItemButton>
        </List>
    </Box>;
    return <>
        <Box
                component="a"
                href="#main-content" onClick={event => { event.preventDefault(); document.getElementById('main-content')?.focus(); }}
                sx={{ position: 'fixed', top: -100, left: 8, zIndex: 2000, bgcolor: 'background.paper', p: 1, '&:focus': { top: 8 } }}>Перейти к содержимому</Box>
        <AppBar
                position="sticky"
                color="inherit"
                elevation={0}
                sx={{ borderBottom: 1, borderColor: 'divider', zIndex: t => t.zIndex.drawer + 1 }}>
            <Toolbar sx={{ minHeight: '64px!important', gap: { xs: .25, sm: 1 }, px: { xs: 1, sm: 3 } }}>
                {privateShell && !desktop && <IconButton onClick={() => setMobile(true)} aria-label="Открыть меню">
                    <MenuIcon />
                </IconButton>}
                <Stack
                        direction="row"
                        spacing={{ xs: .5, sm: 1 }}
                        alignItems="center"
                        component={RouterLink}
                        to={actor ? '/' : '/login'}
                        sx={{ textDecoration: 'none', color: 'primary.main' }}>
                    <BrandMark />
                    <Typography
                            variant="h6"
                            fontWeight={800}
                            color="text.primary"
                            sx={{ letterSpacing: -.6, fontSize: { xs: '1rem', sm: '1.25rem' }, whiteSpace: 'nowrap' }}>Connect<Box component="span" color="primary.main">Hub</Box></Typography>
                </Stack>
                <Box flex={1} minWidth={0}/>
                <IconButton onClick={toggle} aria-label={mode === 'light' ? 'Тёмная тема' : 'Светлая тема'}>
                    {mode === 'light' ? <DarkMode /> : <LightMode />}
                </IconButton>
                {privateShell ? <>
                    <Button
                            onClick={e => setAnchor(e.currentTarget)}
                            aria-label="Меню профиля"
                            color="inherit"
                            sx={{ minWidth: 0, px: { xs: .25, sm: 1 }, flexShrink: 0 }}>
                        <Box sx={{ mr: { xs: 0, sm: 1 } }}>
                            <UserAvatar id={actor!} login={profile.data?.login ?? actor!} size={34} eager/>
                        </Box>
                        <Typography noWrap sx={{ maxWidth: 120, display: { xs: 'none', sm: 'block' } }}>
                            {profile.data?.login ?? actor}
                        </Typography>
                        <ArrowDropDown sx={{ display: { xs: 'none', sm: 'block' } }}/>
                    </Button>
                    <Menu anchorEl={anchor} open={!!anchor} onClose={() => setAnchor(null)}>
                        <MenuItem onClick={() => { setAnchor(null); nav('/profile'); }}>Мой профиль</MenuItem>
                        <MenuItem onClick={exit}>Выйти</MenuItem>
                    </Menu>
                </> : <Button component={RouterLink} to="/about" size="small">О сервисе</Button>}
            </Toolbar>
        </AppBar>
        {privateShell ? <Box display="flex" minHeight="calc(100dvh - 64px)">
            {desktop ? <Box
                    component="nav"
                    aria-label="Основная навигация"
                    sx={{ overflowY: 'auto', width: drawerWidth, flexShrink: 0, bgcolor: 'background.paper', borderRight: 1, borderColor: 'divider', position: 'sticky', top: 64, height: 'calc(100dvh - 64px)' }}>
                {menu}
            </Box> : <Drawer open={mobile} onClose={() => setMobile(false)} slotProps={{ paper: { sx: { width: drawerWidth, pt: 8 } } }}>
                {menu}
            </Drawer>}
            <Box component="main" id="main-content" tabIndex={-1} minWidth={0} flex={1} p={{ xs: 1.5, sm: 3, lg: 4 }}>
                <Box maxWidth={1350} mx="auto">
                    {loc.pathname === '/about' ? content : profile.isPending ? <Loading /> : !profile.data && profile.isError ? <Failure error={profile.error} retry={() => void profile.refetch()}/> : content}
                </Box>
            </Box>
        </Box> : <Box
                component="main"
                id="main-content"
                tabIndex={-1}
                sx={loc.pathname === '/about' ? { maxWidth: 1100, mx: 'auto', p: { xs: 2, md: 4 } } : {}}>
            {content}
        </Box>}
    </>;
}
