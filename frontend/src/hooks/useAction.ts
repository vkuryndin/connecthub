import { useMutation, useQueryClient } from '@tanstack/react-query';
import { errorText, keys } from '../api';
import { useSession, useNotify } from '../context';
export function useAction<T>(fn: (value: T) => Promise<unknown>, success: string, onSuccess?: () => void) {
    const { actor } = useSession();
    const notify = useNotify();
    const client = useQueryClient();
    return useMutation({ mutationFn: fn, onSuccess: async () => {
            if (actor)
                await Promise.all(['friends', 'incoming', 'outgoing'].map(kind => client.invalidateQueries({ queryKey: [...keys.user(actor), kind] })));
            notify(success);
            onSuccess?.();
        }, onError: e => notify(errorText(e), 'error') });
}
