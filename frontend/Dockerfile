# syntax=docker/dockerfile:1
#
# Multi-stage build for the Next Round Prep frontend.
# Stage 1 type-checks and bundles the SPA with Vite.
# Stage 2 serves the static bundle from nginx as an unprivileged user.

# ---------- Stage 1: build ----------
FROM node:22-alpine AS build

WORKDIR /build

# Install dependencies from the lockfile only, so image builds are
# reproducible and never silently upgrade a transitive package.
COPY package.json package-lock.json ./
RUN npm ci --no-fund --no-audit

COPY . .

# VITE_* values are baked into the bundle at build time. They are public by
# definition -- never pass a secret here.
ARG VITE_API_BASE_URL=/api/v1
ARG VITE_APP_NAME="Next Round Prep"
ARG VITE_ENABLE_CODE_RUNNER=false
ENV VITE_API_BASE_URL=${VITE_API_BASE_URL} \
    VITE_APP_NAME=${VITE_APP_NAME} \
    VITE_ENABLE_CODE_RUNNER=${VITE_ENABLE_CODE_RUNNER}

RUN npm run build

# ---------- Stage 2: runtime ----------
FROM nginx:1.27-alpine AS runtime

RUN apk add --no-cache curl

COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /build/dist /usr/share/nginx/html

# nginx:alpine ships an unprivileged "nginx" user; give it ownership of the
# paths it needs so the container can drop root.
RUN touch /var/run/nginx.pid \
    && chown -R nginx:nginx /var/run/nginx.pid /var/cache/nginx /usr/share/nginx/html

USER nginx

EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=5s --start-period=10s --retries=5 \
    CMD curl -fsS http://localhost:8080/healthz || exit 1

CMD ["nginx", "-g", "daemon off;"]
