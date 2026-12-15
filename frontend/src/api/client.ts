export class ApiError extends Error {
    constructor(public status: number, message: string, public requestId?: string) { super(message); this.name = 'ApiError'; }
}
export function errorText(error: unknown): string {
    if (error instanceof ApiError)
        return error.message;
    return 'Не удалось связаться с сервисом. Попробуйте ещё раз.';
}
function httpMessage(status: number, detail?: string) {
    if (status === 401)
        return 'Пользователь не найден или не указан. Войдите снова.';
    if (status === 503 || status >= 500)
        return 'Сервис временно недоступен. Попробуйте ещё раз.';
    const known: Record<string, string> = { 'User not found': 'Пользователь не найден. Проверьте логин.', 'Login is already registered': 'Учётная запись с таким логином уже существует.', 'Unknown referral code': 'Некорректный реферальный код.', 'Invalid referral code format': 'Некорректный реферальный код.', 'Invalid page or size (1\u2013100)': 'Некорректные параметры страницы.', 'Invalid request status': 'Некорректный статус заявки.' };
    if (detail && known[detail])
        return known[detail];
    if (detail && status >= 400 && status < 500)
        return detail;
    return ({ 400: 'Проверьте введённые данные.', 403: 'Операция недоступна.', 404: 'Запись не найдена.', 409: 'Операция конфликтует с текущим состоянием.' } as Record<number, string>)[status] || `Ошибка HTTP ${status}`;
}
/** A bounded request, including reading the response body. Works without AbortSignal.any/timeout. */
export async function request<T>(path: string, actor?: string, options: RequestInit = {}, allowDown = false, validate?: (value: unknown) => value is T): Promise<T> {
    const headers = new Headers(options.headers);
    headers.set('Accept', 'application/json');
    if (actor)
        headers.set('X-User-Id', actor);
    if (options.body != null)
        headers.set('Content-Type', 'application/json');
    const controller = new AbortController();
    const upstream = options.signal;
    const abort = () => controller.abort(upstream?.reason);
    if (upstream?.aborted)
        abort();
    else
        upstream?.addEventListener('abort', abort, { once: true });
    let timedOut = false;
    const timer = setTimeout(() => { timedOut = true; controller.abort(); }, 15000);
    try {
        if (controller.signal.aborted)
            throw controller.signal.reason ?? new DOMException('Aborted', 'AbortError');
        const response = await fetch(path, { ...options, headers, cache: 'no-store', signal: controller.signal });
        const requestId = response.headers.get('X-Request-Id') || undefined;
        if (response.status === 204 && !validate)
            return undefined as T;
        let payload: unknown;
        try {
            payload = await response.json();
        }
        catch (error) {
            if (controller.signal.aborted)
                throw error;
            throw new ApiError(response.ok ? 502 : response.status, response.ok ? 'Сервис вернул некорректный ответ.' : httpMessage(response.status), requestId);
        }
        const detail = payload && typeof payload === 'object' && 'detail' in payload ? String(payload.detail) : undefined;
        if (!response.ok && !(allowDown && response.status === 503 && payload && typeof payload === 'object' && 'status' in payload && payload.status === 'DOWN')) {
            throw new ApiError(response.status, httpMessage(response.status, detail), requestId);
        }
        if (validate && !validate(payload))
            throw new ApiError(502, 'Сервис вернул некорректный ответ.', requestId);
        return payload as T;
    }
    catch (error) {
        if (timedOut && !upstream?.aborted)
            throw new ApiError(504, 'Сервис не ответил вовремя. Попробуйте ещё раз.');
        throw error;
    }
    finally {
        clearTimeout(timer);
        upstream?.removeEventListener('abort', abort);
    }
}
