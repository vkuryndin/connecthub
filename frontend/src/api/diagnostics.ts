import { isObject, isString, isFiniteNumber } from './validation';
export interface Runtime {
    environment?: string;
    uptimeMs?: number;
    startupTime?: string;
    serverTime?: string;
    javaVersion?: string;
    os?: string;
    osVersion?: string;
    architecture?: string;
    hostname?: string;
    ipAddresses?: string[];
    heapUsedBytes?: number;
    heapMaxBytes?: number;
    processCpuPercent?: number;
    threads?: number;
}
export interface Info {
    build: {
        version: string;
        name?: string;
        commit?: string;
        time?: string;
        javalinVersion?: string;
        hibernateVersion?: string;
    };
    runtime?: Runtime;
}
export interface DB {
    status: 'UP' | 'DOWN';
    version?: string;
    schemaVersion?: string;
    latencyMs?: number;
    name?: string;
    server_address?: string;
    server_port?: number;
    client_address?: string;
}
export interface Health {
    status: 'UP' | 'DOWN';
    components?: {
        runtimeInfo: {
            details: {
                runtime: Runtime;
                database: DB;
                version: string;
                application?: string;
            };
        };
    };
}
function optionalFields(value: Record<string, unknown>, fields: string[], check: (v: unknown) => boolean) {
    return fields.every(key => value[key] === undefined || check(value[key]));
}
function isRuntime(v: unknown): v is Runtime {
    return isObject(v) && optionalFields(v, ['environment', 'startupTime', 'serverTime', 'javaVersion', 'os', 'osVersion', 'architecture', 'hostname'], isString)
        && optionalFields(v, ['uptimeMs', 'heapUsedBytes', 'heapMaxBytes', 'processCpuPercent', 'threads'], isFiniteNumber)
        && (v.ipAddresses === undefined || (Array.isArray(v.ipAddresses) && v.ipAddresses.every(isString)));
}
const isHealthStatus = (v: unknown) => v === 'UP' || v === 'DOWN';
function isDatabase(v: unknown): v is DB {
    return isObject(v) && isHealthStatus(v.status)
        && optionalFields(v, ['version', 'schemaVersion', 'name', 'server_address', 'client_address'], x => x === null || isString(x))
        && optionalFields(v, ['latencyMs', 'server_port'], x => x === null || isFiniteNumber(x));
}
export function isInfo(v: unknown): v is Info {
    return isObject(v) && isObject(v.build) && isString(v.build.version)
        && optionalFields(v.build, ['name', 'commit', 'time', 'javalinVersion', 'hibernateVersion'], isString)
        && (v.runtime === undefined || isRuntime(v.runtime));
}
export function isHealth(v: unknown): v is Health {
    if (!isObject(v) || !isHealthStatus(v.status))
        return false;
    if (v.components === undefined)
        return true; // restricted diagnostics
    if (!isObject(v.components) || !isObject(v.components.runtimeInfo))
        return false;
    const d = v.components.runtimeInfo.details;
    return isObject(d) && isString(d.version) && (d.application === undefined || isString(d.application))
        && isRuntime(d.runtime) && isDatabase(d.database);
}
