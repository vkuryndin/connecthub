import { useEffect, type ReactNode } from 'react';
import { Card, Table, TableBody, TableCell, TableContainer, TableHead, TablePagination, TableRow } from '@mui/material';
import { type Page } from '../api';
import type { usePaging } from '../hooks/usePaging';
export const rowsPerPage = [10, 20, 50, 100];
export function PagedTable<T>({ data, paging, columns, renderRow, empty }: {
    data: Page<T>;
    paging: ReturnType<typeof usePaging>;
    columns: string[];
    renderRow: (row: T) => ReactNode;
    empty: ReactNode;
}) {
    const last = Math.max(0, Math.ceil(data.total / paging.size) - 1);
    useEffect(() => {
        if (paging.page > last)
            paging.setPage(last);
    }, [paging.page, last, paging.setPage]);
    return <Card>
        <TableContainer
                role="region"
                aria-label="Таблица пользователей, горизонтальная прокрутка при необходимости"
                tabIndex={0}
                sx={{ overflowX: 'auto', maxWidth: '100%' }}>
            <Table aria-label="Список" sx={{ tableLayout: { xs: 'fixed', md: 'auto' }, minWidth: columns.length > 2 ? 560 : columns.length > 1 ? 350 : 260, '& .MuiTableCell-root': { px: { xs: 1, sm: 2 }, overflowWrap: 'anywhere' }, '& .MuiTableCell-root:first-of-type': { width: { xs: columns.length > 2 ? '44%' : columns.length > 1 ? '70%' : '100%', md: 'auto' } } }}>
                <TableHead>
                    <TableRow>
                        {columns.map(c => <TableCell key={c} sx={{ fontWeight: 700, color: 'text.secondary' }}>
                            {c}
                        </TableCell>)}
                    </TableRow>
                </TableHead>
                <TableBody>
                    {data.items.map(renderRow)}
                </TableBody>
            </Table>
        </TableContainer>
        {data.items.length === 0 && empty}
        <TablePagination
            component="div"
            sx={{ '& .MuiTablePagination-toolbar': { flexWrap: 'wrap', justifyContent: 'flex-end', gap: { xs: .5, sm: 0 }, px: { xs: 1, sm: 2 } }, '& .MuiTablePagination-spacer': { display: { xs: 'none', sm: 'block' } }, '& .MuiTablePagination-selectLabel, & .MuiTablePagination-displayedRows': { my: 1 }, '& .MuiTablePagination-actions': { ml: { xs: .5, sm: 2 } }, '& .MuiTablePagination-input': { mr: { xs: 1, sm: 4 } } }}
            count={data.total}
            page={Math.min(paging.page, last)}
            rowsPerPage={paging.size}
            rowsPerPageOptions={rowsPerPage}
            onPageChange={(_, p) => paging.setPage(p)}
            onRowsPerPageChange={e => paging.setSize(Number(e.target.value))}
            labelRowsPerPage="На странице:"
            labelDisplayedRows={({ from, to, count }) => `${from}–${to} из ${count}`}
            getItemAriaLabel={type => type === 'next' ? 'Следующая страница' : type === 'previous' ? 'Предыдущая страница' : type === 'first' ? 'Первая страница' : 'Последняя страница'}/>
    </Card>;
}
