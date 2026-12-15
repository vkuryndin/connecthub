import { useState } from 'react';
export function usePaging() { const [page, setPage] = useState(0); const [size, setSize] = useState(20); return { page, size, setPage, setSize: (s: number) => { setSize(s); setPage(0); } }; }
