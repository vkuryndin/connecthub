import type { UserSearchResult } from '../api/types';

export const friendButtonLabels: Record<UserSearchResult['relationship'], string> = {
    friend: 'Уже в друзьях',
    outgoing: 'Заявка отправлена',
    incoming: 'Есть входящая заявка',
    available: 'Отправить заявку',
};
