# Skeleton only — not wired into infrastructure/docker-compose.yml yet.
# There is no real src/ to build until Phase 3 (see web-app/README.md).
# Intended shape (multi-stage, static build served by nginx):
#
# FROM node:20-alpine AS build
# WORKDIR /app
# COPY package*.json ./
# RUN npm ci
# COPY . .
# RUN npm run build
#
# FROM nginx:1.27-alpine
# COPY --from=build /app/dist /usr/share/nginx/html
# EXPOSE 80
