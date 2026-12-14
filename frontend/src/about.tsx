import { useEffect, useState } from 'react';
import { Alert, Box, Button, Card, CardContent, Chip, Divider, LinearProgress, Link, Stack, Typography } from '@mui/material';
import Refresh from '@mui/icons-material/Refresh';
import Check from '@mui/icons-material/CheckCircleOutline';
import ErrorOutline from '@mui/icons-material/ErrorOutline';
import Help from '@mui/icons-material/HelpOutline';
import { useQuery } from '@tanstack/react-query';
import { request, uptimeText } from './api';
import { Failure, Loading } from './components/Feedback';
import { InfoCard } from './components/InfoCard';
import { PageTitle } from './components/PageTitle';
declare const __APP_VERSION__: string;
import { isInfo, isHealth, type Info, type Health } from './api/diagnostics';
const mb = (n?: number) => n === undefined ? '—' : `${(n / 1048576).toFixed(1)} МБ`;
const date = (s?: string) => s && s !== 'unknown' ? new Date(s).toLocaleString('ru-RU', { timeZone: 'UTC' }) + ' UTC' : '—';
function Field({ label, value }: {
    label: string;
    value: React.ReactNode;
}) { return <Stack
            direction={{ xs: 'column', sm: 'row' }}
            justifyContent="space-between"
            alignItems={{ xs: 'flex-start', sm: 'baseline' }}
            spacing={{ xs: .5, sm: 2 }}>
        <Typography color="text.secondary" variant="body2">
            {label}
        </Typography>
        <Typography
                textAlign={{ xs: 'left', sm: 'right' }}
                fontWeight={600}
                sx={{ minWidth: 0, maxWidth: '100%', overflowWrap: 'anywhere' }}>
            {value ?? '—'}
        </Typography>
    </Stack>; }
function Component({ label, detail, status }: {
    label: string;
    detail?: string;
    status?: 'UP' | 'DOWN';
}) { return <Stack direction="row" alignItems="center" spacing={2}>
        {status === 'UP' ? <Check color="success"/> : status === 'DOWN' ? <ErrorOutline color="error"/> : <Help color="action"/>}
        <Box flex={1} minWidth={0} sx={{ overflowWrap: 'anywhere' }}>
            <Typography fontWeight={600}>
                {label}
            </Typography>
            {detail && <Typography variant="caption" color="text.secondary">
                {detail}
            </Typography>}
        </Box>
        <Typography variant="body2" color={status === 'UP' ? 'success.main' : status === 'DOWN' ? 'error.main' : 'text.secondary'}>
            {status ?? 'Не определено'}
        </Typography>
    </Stack>; }
const healthOptions = { refetchInterval: 30000, refetchIntervalInBackground: false, retry: false };
function useHealthCheck(path: string) {
    return useQuery({ ...healthOptions, queryKey: ['diagnostics', path], queryFn: ({ signal }) => request<Health>(path, undefined, { signal }, true, isHealth) });
}
function healthStatus(query: {
    isError: boolean;
    data?: Health;
}) { return query.isError ? undefined : query.data?.status; }
function Uptime({ base, sampledAt }: {
    base?: number;
    sampledAt: number;
}) {
    const [now, setNow] = useState(Date.now());
    useEffect(() => {
        if (base === undefined)
            return;
        const update = () => { if (!document.hidden)
            setNow(Date.now()); };
        update();
        const timer = setInterval(update, 1000);
        document.addEventListener('visibilitychange', update);
        return () => { clearInterval(timer); document.removeEventListener('visibilitychange', update); };
    }, [base, sampledAt]);
    return <>
        {base === undefined ? '—' : uptimeText(base + Math.max(0, now - sampledAt))}
    </>;
}
function SummaryCard({ label, children }: {
    label: string;
    children: React.ReactNode;
}) {
    return <Card sx={{ minWidth: 0 }}>
        <CardContent>

            <Typography color="text.secondary" variant="body2">
                {label}
            </Typography>

            <Typography variant="h6" fontWeight={700} mt={1} sx={{ overflowWrap: 'anywhere' }}>
                {children}
            </Typography>

        </CardContent>
    </Card>;
}
export function About() {
    const opts = healthOptions;
    const overall = useHealthCheck('/actuator/health');
    const live = useHealthCheck('/actuator/health/liveness');
    const ready = useHealthCheck('/actuator/health/readiness');
    const info = useQuery({ ...opts, queryKey: ['diagnostics', 'info'], queryFn: ({ signal }) => request<Info>('/actuator/info', undefined, { signal }, false, isInfo) });
    const health = useQuery({ ...opts, queryKey: ['diagnostics', 'health'], queryFn: async ({ signal }) => { const start = performance.now(); const body = await request<Health>('/actuator/health/environment', undefined, { signal }, true, isHealth); return { body, latencyMs: Math.round(performance.now() - start) }; } });
    const runtime = (!health.isError ? health.data?.body.components?.runtimeInfo.details.runtime : undefined) ?? (!info.isError ? info.data?.runtime : undefined);
    const db = health.isError ? undefined : health.data?.body.components?.runtimeInfo.details.database;
    const build = info.data?.build;
    const status = [overall, live, ready].some(q => q.isError || q.data?.status === 'DOWN') || health.isError || health.data?.body.status === 'DOWN' ? 'DOWN' : [overall, live, ready].every(q => q.data?.status === 'UP') && health.data?.body.status === 'UP' ? 'UP' : undefined;
    const backend = info.isError ? 'DOWN' : info.isSuccess ? 'UP' : undefined;
    const sampledAt = health.data?.body.components ? health.dataUpdatedAt : info.dataUpdatedAt;
    const expanded = !health.isError && !!health.data?.body.components;
    const checks = [overall, live, ready, health, info];
    const lastCheck = Math.max(...checks.map(q => Math.max(q.dataUpdatedAt, q.errorUpdatedAt)));
    const refresh = () => { void Promise.all(checks.map(q => q.refetch())); };
    return <>
        <PageTitle
            title="О сервисе"
            subtitle="Техническое состояние ConnectHub"
            action={<Button variant="outlined" startIcon={<Refresh />} disabled={checks.some(q => q.isFetching)} onClick={refresh}>Обновить</Button>}/>
        <Box mb={3}>
            <InfoCard title="ConnectHub — сервис друзей и реферальных приглашений">
                <Stack spacing={1}>
                    <Typography>ConnectHub позволяет пользователям находить друг друга по логину или ID, отправлять и принимать заявки в друзья, управлять списком друзей и приглашать новых пользователей с помощью персональных реферальных кодов и ссылок.</Typography>
                    <Typography color="text.secondary">Сервис разработан в рамках командного учебного проекта и демонстрирует реализацию социальных связей и реферальной системы.</Typography>
                </Stack>
            </InfoCard>
        </Box>
        {info.isError && <Box mb={2}>
            <Failure error={info.error} retry={() => void info.refetch()}/>
        </Box>}
        {health.isError && <Box mb={2}>
            <Failure error={health.error} retry={() => void health.refetch()}/>
        </Box>}
        <Stack direction={{ xs: 'column', sm: 'row' }} alignItems={{ xs: 'flex-start', sm: 'center' }} spacing={2} mb={3}>
            <Chip label={status === 'UP' ? 'Сервис работает' : status === 'DOWN' ? 'Нарушена работа' : 'Проверка…'} color={status === 'UP' ? 'success' : status === 'DOWN' ? 'error' : 'default'}/>
            <Typography color="text.secondary" variant="caption">Автообновление: 30 сек.</Typography>
        </Stack>
        <Box
                display="grid"
                gridTemplateColumns={{ xs: 'minmax(0,1fr)', sm: 'repeat(2,minmax(0,1fr))', lg: 'repeat(4,minmax(0,1fr))' }}
                gap={2}
                mb={3}>
            <SummaryCard label="Версия backend">
                {build?.version ?? '—'}
            </SummaryCard>

            <SummaryCard label="Версия frontend">
                {__APP_VERSION__}
            </SummaryCard>

            <SummaryCard label="Время работы">
                <Uptime base={backend === 'DOWN' ? undefined : runtime?.uptimeMs} sampledAt={sampledAt}/>
            </SummaryCard>

            <SummaryCard label="Окружение">
                {runtime?.environment ?? '—'}
            </SummaryCard>
        </Box>
        <Stack spacing={3}>
            <InfoCard title="Состояние приложения · Health Check">
                <Stack spacing={2} divider={<Divider flexItem/>}>

                    <Component label="Общий статус" detail="/actuator/health" status={healthStatus(overall)}/>

                    <Component label="Работоспособность (Liveness)" detail="/actuator/health/liveness" status={healthStatus(live)}/>

                    <Component label="Готовность к запросам (Readiness)" detail="/actuator/health/readiness" status={healthStatus(ready)}/>

                    <Component
                        label="Диагностика окружения"
                        detail="/actuator/health/environment"
                        status={health.isError ? undefined : health.data?.body.status}/>

                    <Component label="Подключение к PostgreSQL" detail="Результат диагностического SQL-запроса" status={db?.status}/>

                    <Typography variant="caption" color="text.secondary">Последняя проверка: {lastCheck ? new Date(lastCheck).toLocaleString('ru-RU') : '—'}</Typography>

                    {[overall, live, ready].some(q => q.isError) && <Alert severity="warning">Не удалось получить часть статусов. Повторите проверку.</Alert>}

                </Stack>
            </InfoCard>
            <InfoCard title="Состояние компонентов">
                <Stack spacing={2} divider={<Divider flexItem/>}>
                    <Component label="Frontend" detail="React SPA" status="UP"/>
                    <Component label="Backend API" detail="Java / Javalin" status={backend}/>
                    <Component
                        label="PostgreSQL"
                        detail={db?.latencyMs === undefined ? undefined : `Ответ проверочного запроса: ${db.latencyMs} мс`}
                        status={db?.status}/>
                    <Component
                        label="Flyway"
                        detail={db?.schemaVersion ? `Версия схемы: ${db.schemaVersion}` : undefined}
                        status={db?.status === 'UP' && db.schemaVersion && db.schemaVersion !== 'unknown' ? 'UP' : undefined}/>
                </Stack>
            </InfoCard>
            {expanded ? <InfoCard title="Показатели работы">
                <Stack spacing={2}>
                    <Field label="Память JVM Heap" value={`${mb(runtime?.heapUsedBytes)} / ${mb(runtime?.heapMaxBytes)}`}/>
                    {runtime?.heapMaxBytes && runtime.heapUsedBytes !== undefined ? <LinearProgress variant="determinate" value={Math.min(100, 100 * runtime.heapUsedBytes / runtime.heapMaxBytes)}/> : null}
                    <Field label="Загрузка CPU процесса" value={runtime?.processCpuPercent === undefined ? '—' : `${runtime.processCpuPercent.toFixed(1)}%`}/>
                    {runtime?.processCpuPercent !== undefined && <LinearProgress variant="determinate" value={Math.min(100, runtime.processCpuPercent)}/>}
                    <Field label="Потоки JVM" value={runtime?.threads}/>
                    <Field label="Ответ API (из браузера)" value={health.isError || health.data?.latencyMs === undefined ? '—' : `${health.data.latencyMs} мс`}/>
                </Stack>
            </InfoCard> : health.isSuccess ? <Alert severity="info">Расширенная диагностика отключена.</Alert> : health.isPending ? <Loading /> : null}
            <InfoCard title="Диагностика окружения">
                <Stack spacing={1.5} divider={<Divider flexItem/>}>

                    <Field label="Приложение" value={health.isError ? build?.name : health.data?.body.components?.runtimeInfo.details.application ?? build?.name}/>

                    <Field label="Версия" value={build?.version}/>
                    <Field label="Окружение" value={runtime?.environment}/>

                    <Field label="Java" value={runtime?.javaVersion}/>
                    <Field label="Операционная система" value={runtime?.os}/>

                    <Field label="Версия ОС / ядра" value={runtime?.osVersion}/>
                    <Field label="Архитектура" value={runtime?.architecture}/>

                    <Field label="Имя хоста / контейнера" value={runtime?.hostname}/>
                    <Field label="IP-адреса приложения" value={runtime?.ipAddresses?.join(', ') || undefined}/>

                    <Typography variant="caption" color="text.secondary">Сведения относятся к окружению backend, а не к компьютеру пользователя.</Typography>

                </Stack>
            </InfoCard>
            <InfoCard title="База данных PostgreSQL">
                <Stack spacing={1.5} divider={<Divider flexItem/>}>

                    <Field label="Название базы данных" value={db?.name}/>
                    <Field label="Версия PostgreSQL" value={db?.version}/>

                    <Field label="IP-адрес сервера БД" value={db?.server_address}/>
                    <Field label="Порт сервера БД" value={db?.server_port}/>

                    <Field label="IP-адрес клиента со стороны БД" value={db?.client_address}/>
                    <Field label="Версия схемы Flyway" value={db?.schemaVersion}/>

                </Stack>
            </InfoCard>
            <InfoCard title="Информация о сборке">
                <Stack divider={<Divider flexItem/>} spacing={1.5}>
                    <Field label="Запуск сервиса" value={date(runtime?.startupTime)}/>
                    <Field label="Серверное время (последний опрос)" value={date(runtime?.serverTime)}/>
                    {build?.time && <Field label="Дата сборки" value={date(build.time)}/>}
                    {build?.commit && <Field label="Git commit" value={build.commit === 'unknown' ? '—' : build.commit.slice(0, 12)}/>}
                    {build?.javalinVersion && <Field label="Javalin" value={build.javalinVersion}/>}
                    {build?.hibernateVersion && <Field label="Hibernate ORM" value={build.hibernateVersion}/>}
                </Stack>
            </InfoCard>
            <InfoCard title="Разработчикам">
                <Stack spacing={1}>
                    <Link href="/swagger-ui/index.html" target="_blank" rel="noopener noreferrer">Swagger / OpenAPI</Link>
                    <Link href="/v3/api-docs" target="_blank" rel="noopener noreferrer">OpenAPI JSON</Link>
                    <Link href="/actuator/health" target="_blank" rel="noopener noreferrer">Health Check · JSON</Link>
                    <Link href="/actuator/health/environment" target="_blank" rel="noopener noreferrer">Диагностика окружения · JSON</Link>
                    <Link href="https://github.com/vkuryndin/connecthub" target="_blank" rel="noopener noreferrer">GitHub Repository</Link>
                </Stack>
            </InfoCard>
            <Typography color="text.secondary" variant="caption">Последнее успешное обновление: {health.dataUpdatedAt ? new Date(health.dataUpdatedAt).toLocaleString('ru-RU') : '—'}</Typography>
        </Stack>
    </>;
}
