# syntax=docker/dockerfile:1

# ============================================================
# Frontend (Next.js 15) - production image (multi-stage, standalone)
# ============================================================

# ---- deps: cài dependencies theo lockfile (cache ~/.npm giữa các lần build) ----
FROM node:20-alpine AS deps
RUN apk add --no-cache libc6-compat
WORKDIR /app
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci

# ---- builder: build app (NEXT_PUBLIC_* được nhúng vào bundle tại đây) ----
FROM node:20-alpine AS builder
WORKDIR /app
COPY --from=deps /app/node_modules ./node_modules
COPY . .
# NEXT_PUBLIC_* dùng ở phía client (trình duyệt) -> cần truyền lúc build.
ARG NEXT_PUBLIC_API_BASE_URL=http://localhost:8087
ARG NEXT_PUBLIC_KEYCLOAK_URL=http://localhost:8180
ARG NEXT_PUBLIC_KEYCLOAK_REALM=restaurant-realm
ARG NEXT_PUBLIC_KEYCLOAK_CLIENT_ID=api-gateway
ENV NEXT_PUBLIC_API_BASE_URL=$NEXT_PUBLIC_API_BASE_URL
ENV NEXT_PUBLIC_KEYCLOAK_URL=$NEXT_PUBLIC_KEYCLOAK_URL
ENV NEXT_PUBLIC_KEYCLOAK_REALM=$NEXT_PUBLIC_KEYCLOAK_REALM
ENV NEXT_PUBLIC_KEYCLOAK_CLIENT_ID=$NEXT_PUBLIC_KEYCLOAK_CLIENT_ID
ENV NEXT_TELEMETRY_DISABLED=1
# Cache .next/cache giữa các lần build -> lần build sau nhanh hơn đáng kể.
RUN --mount=type=cache,target=/app/.next/cache \
    sh -c 'mkdir -p public && npm run build'

# ---- runner: chỉ chạy server standalone ----
FROM node:20-alpine AS runner
WORKDIR /app
ENV NODE_ENV=production
ENV NEXT_TELEMETRY_DISABLED=1
ENV PORT=3000
ENV HOSTNAME=0.0.0.0
RUN addgroup -S app && adduser -S app -G app
COPY --from=builder /app/public ./public
COPY --from=builder --chown=app:app /app/.next/standalone ./
COPY --from=builder --chown=app:app /app/.next/static ./.next/static
USER app
EXPOSE 3000
CMD ["node", "server.js"]
