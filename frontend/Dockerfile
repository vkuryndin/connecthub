FROM node:24-bookworm-slim AS build
WORKDIR /app/frontend
COPY frontend/package*.json ./
# A committed lockfile is preferred; the first install creates it on a connected workstation.
RUN if [ ! -f package-lock.json ]; then npm install --package-lock-only --ignore-scripts --no-fund && npm audit --audit-level=low; fi \
    && npm ci
COPY VERSION /app/VERSION
COPY frontend/ ./
RUN npm run build
FROM nginx:1.30.8-alpine
COPY frontend/default.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/frontend/dist/ /usr/share/nginx/html/
HEALTHCHECK --interval=30s --timeout=6s --start-period=10s --retries=3 \
    CMD wget -q -T 5 -O /dev/null http://127.0.0.1/ || exit 1
