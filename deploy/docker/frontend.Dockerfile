# ── Stage 1: Build ────────────────────────────────────────────────────────
# Upgraded: node 20 -> 26 LTS (Phase 1 stack upgrade)
FROM node:26-alpine AS build

WORKDIR /app

# Copy dependency manifests first for layer caching
COPY frontend/package.json frontend/package-lock.json* ./

# Install full dependencies (including Vite in devDependencies required for build)
RUN npm ci

# Copy full frontend source
COPY frontend/ .

# Accept build-time env (Vite bakes it in at build time)
ARG VITE_API_BASE_URL=
ENV VITE_API_BASE_URL=$VITE_API_BASE_URL

RUN npm run build

# ── Stage 2: Serve ────────────────────────────────────────────────────────
# Upgraded: nginx 1.27-alpine -> 1.30.8-alpine (Phase 1 stack upgrade)
FROM nginx:1.30.8-alpine

# Copy built assets
COPY --from=build /app/dist /usr/share/nginx/html

# Nginx config for SPA routing
COPY deploy/docker/nginx.conf /etc/nginx/conf.d/default.conf

EXPOSE 80
CMD ["nginx", "-g", "daemon off;"]
