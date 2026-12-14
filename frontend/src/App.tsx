import { lazy, useEffect } from 'react';
import { Navigate, Outlet, Route, Routes, useLocation } from 'react-router-dom';
import { Shell } from './layouts/Shell';
import { useSession } from './context';
const Login = lazy(() => import('./auth').then(m => ({ default: m.Login })));
const Register = lazy(() => import('./auth').then(m => ({ default: m.Register })));
const Home = lazy(() => import('./pages/Home').then(m => ({ default: m.Home })));
const Friends = lazy(() => import('./pages/Friends').then(m => ({ default: m.Friends })));
const RequestsPage = lazy(() => import('./pages/RequestsPage').then(m => ({ default: m.RequestsPage })));
const Referrals = lazy(() => import('./pages/Referrals').then(m => ({ default: m.Referrals })));
const ProfilePage = lazy(() => import('./pages/ProfilePage').then(m => ({ default: m.ProfilePage })));
const About = lazy(() => import('./about').then(m => ({ default: m.About })));
function ScrollReset() {
    const { pathname } = useLocation();
    useEffect(() => { window.scrollTo(0, 0); }, [pathname]);
    return null;
}
function Protected() { return useSession().actor ? <Outlet /> : <Navigate to="/login" replace/>; }
function LoginRoute() { return useSession().actor ? <Navigate to="/" replace/> : <Login />; }
export default function App() {
    return <>
        <ScrollReset />
        <Routes>

            <Route element={<Shell />}>

                <Route path="login" element={<LoginRoute />}/>

                <Route path="register" element={<Register />}/>

                <Route path="join" element={<Register />}/>

                <Route path="about" element={<About />}/>

                <Route element={<Protected />}>

                    <Route index element={<Home />}/>

                    <Route path="friends" element={<Friends />}/>

                    <Route path="requests" element={<RequestsPage />}/>

                    <Route path="referrals" element={<Referrals />}/>

                    <Route path="profile" element={<ProfilePage />}/>

                </Route>

                <Route path="*" element={<Navigate to="/" replace/>}/>

            </Route>

        </Routes>
    </>;
}
