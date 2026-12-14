import { useEffect, useState } from 'react';
import { Alert, Box, Button, Card, CardContent, Chip, Divider, LinearProgress, Link, Stack, Typography } from '@mui/material';
import Refresh from '@mui/icons-material/Refresh';
import Check from '@mui/icons-material/CheckCircleOutline';
import ErrorOutline from '@mui/icons-material/ErrorOutline';
import Help from '@mui/icons-material/HelpOutline';
import { useQuery } from '@tanstack/react-query';
import { request, uptimeText } from './api';
import { Failure, InfoCard, Loading, PageTitle } from './components';
declare const __APP_VERSION__: string;
interface Runtime {
    environment?: string;
    uptimeMs?: number;
    startupTime?: string;
    serverTime?: string;
    javaVersion?: string;
    heapUsedBytes?: number;
    heapMaxBytes?: number;
    processCpuPercent?: number;
    threads?: number;
}
interface Info {
    build: {
        version: string;
        commit?: string;
        time?: string;
        javalinVersion?: string;
        hibernateVersion?: string;
    };
    runtime?: Runtime;
}
interface DB {
    status: 'UP' | 'DOWN';
    version?: string;
    schemaVersion?: string;
    latencyMs?: number;
}
interface Health {
    status: 'UP' | 'DOWN';
    components?: {
        runtimeInfo: {
            details: {
                runtime: Runtime;
                database: DB;
                version: string;
            };
        };
    };
}
const mb = (n?: number) => n === undefined ? '—' : `${(n / 1048576).toFixed(1)} МБ`;
const date = (s?: string) => s && s !== 'unknown' ? new Date(s).toLocaleString('ru-RU', { timeZone: 'UTC' }) + ' UTC' : '—';
function Field({ label, value }: {
    label: string;
    value: React.ReactNode;
}) { return <Stack direction="row" justifyContent="space-between" alignItems="baseline" spacing={2}><Typography color="text.secondary" variant="body2">{label}</Typography><Typography textAlign="right" fontWeight={600} sx={{ overflowWrap: 'anywhere' }}>{value ?? '—'}</Typography></Stack>; }
function Component({ label, detail, status }: {
    label: string;
    detail?: string;
    status?: 'UP' | 'DOWN';
}) { return <Stack direction="row" alignItems="center" spacing={2}>{status === 'UP' ? <Check color="success"/> : status === 'DOWN' ? <ErrorOutline color="error"/> : <Help color="action"/>}<Box flex={1}><Typography fontWeight={600}>{label}</Typography>{detail && <Typography variant="caption" color="text.secondary">{detail}</Typography>}</Box><Typography variant="body2" color={status === 'UP' ? 'success.main' : status === 'DOWN' ? 'error.main' : 'text.secondary'}>{status === 'UP' ? 'Доступен' : status === 'DOWN' ? 'Недоступен' : 'Не определено'}</Typography></Stack>; }
export function About() { const [now, setNow] = useState(Date.now()); useEffect(() => { const timer = setInterval(() => setNow(Date.now()), 1000); return () => clearInterval(timer); }, []); const opts = { refetchInterval: 30000, refetchIntervalInBackground: false, retry: false }; const info = useQuery({ ...opts, queryKey: ['diagnostics', 'info'], queryFn: ({ signal }) => request<Info>('/actuator/info', undefined, { signal }) }); const health = useQuery({ ...opts, queryKey: ['diagnostics', 'health'], queryFn: async ({ signal }) => { const start = performance.now(); const body = await request<Health>('/actuator/health/environment', undefined, { signal }, true); return { body, latencyMs: Math.round(performance.now() - start) }; } }); const runtime = (!health.isError ? health.data?.body.components?.runtimeInfo.details.runtime : undefined) ?? (!info.isError ? info.data?.runtime : undefined); const db = health.isError ? undefined : health.data?.body.components?.runtimeInfo.details.database; const build = info.data?.build; const status = health.isError ? 'DOWN' : health.data?.body.status; const backend = info.isError ? 'DOWN' : info.isSuccess ? 'UP' : undefined; const sampledAt = health.data?.body.components ? health.dataUpdatedAt : info.dataUpdatedAt; const uptime = runtime?.uptimeMs === undefined || backend === 'DOWN' ? '—' : uptimeText(runtime.uptimeMs + Math.max(0, now - sampledAt)); const expanded = !health.isError && !!health.data?.body.components; return <><PageTitle title="О сервисе" subtitle="Техническое состояние ConnectHub" action={<Button variant="outlined" startIcon={<Refresh />} disabled={info.isFetching || health.isFetching} onClick={() => { void info.refetch(); void health.refetch(); }}>Обновить</Button>}/>{info.isError && <Box mb={2}><Failure error={info.error} retry={() => void info.refetch()}/></Box>}{health.isError && <Box mb={2}><Failure error={health.error} retry={() => void health.refetch()}/></Box>}<Stack direction="row" alignItems="center" spacing={2} mb={3}><Chip label={status === 'UP' ? 'Сервис работает' : status === 'DOWN' ? 'Нарушена работа' : 'Проверка…'} color={status === 'UP' ? 'success' : status === 'DOWN' ? 'error' : 'default'}/><Typography color="text.secondary" variant="caption">Автообновление: 30 сек.</Typography></Stack><Box display="grid" gridTemplateColumns={{ xs: '1fr 1fr', lg: 'repeat(4,minmax(0,1fr))' }} gap={2} mb={3}>{[['Версия backend', build?.version ?? '—'], ['Версия frontend', __APP_VERSION__], ['Время работы', uptime], ['Окружение', runtime?.environment ?? '—']].map(([label, value]) => <Card key={label}><CardContent><Typography color="text.secondary" variant="body2">{label}</Typography><Typography variant="h6" fontWeight={700} mt={1} sx={{ overflowWrap: 'anywhere' }}>{value}</Typography></CardContent></Card>)}</Box><Stack spacing={3}><InfoCard title="Состояние компонентов"><Stack spacing={2} divider={<Divider flexItem/>}><Component label="Frontend" detail="React SPA" status="UP"/><Component label="Backend API" detail="Java / Javalin" status={backend}/><Component label="PostgreSQL" detail={db?.latencyMs === undefined ? undefined : `Ответ проверочного запроса: ${db.latencyMs} мс`} status={db?.status}/><Component label="Flyway" detail={db?.schemaVersion ? `Версия схемы: ${db.schemaVersion}` : undefined} status={db?.status === 'UP' && db.schemaVersion && db.schemaVersion !== 'unknown' ? 'UP' : undefined}/></Stack></InfoCard>{expanded ? <InfoCard title="Показатели работы"><Stack spacing={2}><Field label="Память JVM Heap" value={`${mb(runtime?.heapUsedBytes)} / ${mb(runtime?.heapMaxBytes)}`}/>{runtime?.heapMaxBytes && runtime.heapUsedBytes !== undefined ? <LinearProgress variant="determinate" value={Math.min(100, 100 * runtime.heapUsedBytes / runtime.heapMaxBytes)}/> : null}<Field label="Загрузка CPU процесса" value={runtime?.processCpuPercent === undefined ? '—' : `${runtime.processCpuPercent.toFixed(1)}%`}/>{runtime?.processCpuPercent !== undefined && <LinearProgress variant="determinate" value={Math.min(100, runtime.processCpuPercent)}/>}<Field label="Потоки JVM" value={runtime?.threads}/><Field label="Ответ API (из браузера)" value={health.isError || health.data?.latencyMs === undefined ? '—' : `${health.data.latencyMs} мс`}/></Stack></InfoCard> : health.isSuccess ? <Alert severity="info">Расширенная диагностика отключена.</Alert> : health.isPending ? <Loading /> : null}<InfoCard title="Информация о сборке"><Stack divider={<Divider flexItem/>} spacing={1.5}><Field label="Запуск сервиса" value={date(runtime?.startupTime)}/><Field label="Серверное время (последний опрос)" value={date(runtime?.serverTime)}/>{build?.time && <Field label="Дата сборки" value={date(build.time)}/>}{build?.commit && <Field label="Git commit" value={build.commit === 'unknown' ? '—' : build.commit.slice(0, 12)}/>}{runtime?.javaVersion && <Field label="Java" value={runtime.javaVersion}/>}{build?.javalinVersion && <Field label="Javalin" value={build.javalinVersion}/>}{build?.hibernateVersion && <Field label="Hibernate ORM" value={build.hibernateVersion}/>}{db?.version && <Field label="PostgreSQL" value={db.version}/>}</Stack></InfoCard><InfoCard title="Ресурсы проекта"><Stack spacing={1}><Link href="/swagger-ui/index.html" target="_blank" rel="noopener noreferrer">Swagger UI — документация REST API</Link><Link href="https://github.com/vkuryndin/connecthub" target="_blank" rel="noopener noreferrer">GitHub — исходный код</Link></Stack></InfoCard><Typography color="text.secondary" variant="caption">Последнее успешное обновление: {health.dataUpdatedAt ? new Date(health.dataUpdatedAt).toLocaleString('ru-RU') : '—'}</Typography></Stack></>; }
