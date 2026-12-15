import React from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { ApiError } from './api';
import { SessionProvider } from './context';
import App from './App';
import { ErrorBoundary } from './components/ErrorBoundary';
const client = new QueryClient({ defaultOptions: { queries: { staleTime: 15000, retry: (count, error) => count < 1 && (!(error instanceof ApiError) || error.status >= 500), refetchOnWindowFocus: true }, mutations: { retry: false } } });
createRoot(document.getElementById('root')!).render(<React.StrictMode>
        <QueryClientProvider client={client}>
            <SessionProvider>
                <BrowserRouter>
                    <ErrorBoundary>
                        <App />
                    </ErrorBoundary>
                </BrowserRouter>
            </SessionProvider>
        </QueryClientProvider>
    </React.StrictMode>);
