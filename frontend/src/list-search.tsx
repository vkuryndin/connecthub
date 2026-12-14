import { useCallback, useEffect, useState } from 'react';
import { Box, IconButton, InputAdornment, TextField } from '@mui/material';
import Search from '@mui/icons-material/Search';
import Clear from '@mui/icons-material/Clear';
import { useQuery, type QueryKey } from '@tanstack/react-query';
import type { Page, User } from './api';
import { debounceSearch, fetchWholeList, fullListKey, normalizeSearch, searchPage, type FetchPage } from './search-list';
import type { usePaging } from './hooks/usePaging';
export function useSearchInput(paging: ReturnType<typeof usePaging>) {
    const [input, setInput] = useState('');
    const [debounced, setDebounced] = useState('');
    const normalized = normalizeSearch(input);
    const term = normalized ? debounced : '';
    const { setPage } = paging;
    useEffect(() => {
        if (!normalized) {
            setDebounced('');
            return;
        }
        return debounceSearch(normalized, value => { setPage(0); setDebounced(value); });
    }, [normalized, setPage]);
    return { input, term, waiting: normalized !== term, change: (value: string) => {
            if (!normalizeSearch(value)) {
                setDebounced('');
                setPage(0);
            }
            setInput(value);
        } };
}
export function SearchField({ search, inline = false }: {
    search: ReturnType<typeof useSearchInput>;
    inline?: boolean;
}) {
    return <Box mb={inline ? 0 : 2} sx={inline ? { width: '100%', maxWidth: { sm: 420 }, minWidth: 0 } : undefined}>
        <TextField
            size="small"
            label="Поиск по логину или ID"
            value={search.input}
            onChange={event => search.change(event.target.value)}
            fullWidth
            autoComplete="off"
            sx={{ maxWidth: inline ? 'none' : 420 }}
            slotProps={{ input: {
                startAdornment: <InputAdornment position="start">
            <Search color="action"/>
        </InputAdornment>,
                endAdornment: search.input ? <InputAdornment position="end">
            <IconButton size="small" aria-label="Очистить поиск" onClick={() => search.change('')} edge="end">
                <Clear fontSize="small"/>
            </IconButton>
        </InputAdornment> : undefined,
            } }}/>
    </Box>;
}
export function useListQuery<T extends {
    id: string;
}>({ id, kind, status, paging, term, enabled = true, pageKey, fetchPage, user }: {
    id: string;
    kind: string;
    status?: string;
    paging: ReturnType<typeof usePaging>;
    term: string;
    enabled?: boolean;
    pageKey: QueryKey;
    fetchPage: FetchPage<T>;
    user: (item: T) => User;
}) {
    const active = !!term;
    const select = useCallback((data: Page<T>) => active ? searchPage(data, term, paging.page, paging.size, user) : data, [active, term, paging.page, paging.size, user]);
    return useQuery<Page<T>, Error, Page<T> & {
        sourceTotal?: number;
    }>({
        queryKey: active ? fullListKey(id, kind, status) : pageKey,
        queryFn: ({ signal }) => active ? fetchWholeList(fetchPage, signal) : fetchPage(paging.page, paging.size, signal),
        select,
        gcTime: active ? 120000 : 300000,
        // A changing list is already retried once by fetchWholeList.
        retry: active ? false : undefined,
        enabled,
        staleTime: active ? 60000 : 15000,
        // Only search-mode data is reused for consecutive edits; regular page queries stay paginated.
    });
}
