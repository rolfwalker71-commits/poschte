FROM node:22-alpine AS deps
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --omit=dev

FROM node:22-alpine
RUN apk add --no-cache tzdata \
 && printf '#!/bin/sh\nexec node --experimental-strip-types /app/src/cli.ts "$@"\n' > /usr/local/bin/poschte \
 && chmod +x /usr/local/bin/poschte
ENV NODE_ENV=production TZ=Europe/Zurich PORT=5211 DB_PATH=/data/poschte.db
WORKDIR /app
COPY --from=deps /app/node_modules ./node_modules
COPY package.json ./
COPY src ./src
COPY web ./web
# Bilder und Schrift der Web-App stammen aus der Android-App (Build-Kontext «app»).
COPY --from=app assets ./app-src/assets
COPY --from=app res/drawable-nodpi ./app-src/res/drawable-nodpi
COPY --from=app res/drawable-night-nodpi ./app-src/res/drawable-night-nodpi
COPY --from=app res/font ./app-src/res/font
RUN mkdir /data && chown node:node /data
USER node
VOLUME /data
EXPOSE 5211
HEALTHCHECK --interval=30s --timeout=5s CMD wget -qO- "http://127.0.0.1:${PORT}/api/health" || exit 1
CMD ["node", "--experimental-strip-types", "src/main.ts"]
