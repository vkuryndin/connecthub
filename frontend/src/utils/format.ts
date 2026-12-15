export function referralLink(code: string, origin = window.location.origin) { return new URL('/join?' + new URLSearchParams({ ref: code }), origin).href; }
export function validLogin(login: string) { return /\S/u.test(login) && [...login].length <= 255 && !/[\p{Cc}\p{Cs}]/u.test(login); }
export function validId(id: string) { return /\S/u.test(id) && [...id].length <= 128 && !/[\p{Cc}\p{Cs}]/u.test(id); }
export function validReferral(code: string) { return /^[A-Z0-9]{8}$/.test(code); }
export function uptimeText(ms: number) { const sec = Math.max(0, Math.floor(ms / 1000)); return `${Math.floor(sec / 86400)} д. ${Math.floor(sec % 86400 / 3600)} ч. ${Math.floor(sec % 3600 / 60)} мин. ${sec % 60} сек.`; }
export async function copyText(text: string) {
    if (window.isSecureContext && navigator.clipboard) {
        try {
            await navigator.clipboard.writeText(text);
            return;
        }
        catch { /* try legacy fallback */ }
    }
    const el = document.createElement('textarea');
    el.value = text;
    el.style.position = 'fixed';
    el.style.opacity = '0';
    document.body.appendChild(el);
    el.select();
    try {
        if (!document.execCommand('copy'))
            throw new Error('Copy failed');
    }
    finally {
        el.remove();
    }
}
