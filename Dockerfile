# ---- Build: Angular ----
FROM node:24-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npx ng build --configuration production

# ---- Σερβίρισμα: Caddy (στατικά αρχεία + /api προς το backend + HTTPS) ----
FROM caddy:2-alpine
COPY --from=build /app/dist/team-frontend/browser /srv
