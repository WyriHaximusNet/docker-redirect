FROM node:24.24.0-alpine AS install-dependencies

WORKDIR /opt/app
COPY ./package.json ./package-lock.json /opt/app/
RUN npm ci --omit=dev

FROM node:24.24.0-alpine

# npm and friends are only needed to install, leaving them out leaves their vulnerabilities out as well
RUN set -x \
    && apk upgrade --no-cache \
    && rm -rf /usr/local/lib/node_modules /usr/local/bin/npm /usr/local/bin/npx /usr/local/bin/corepack /opt/yarn* /usr/local/bin/yarn* \
    && addgroup -g 666 app \
    && adduser -u 666 -D -G app app

EXPOSE 7132
EXPOSE 7133
WORKDIR /opt/app

COPY ./app.js ./package.json /opt/app/
COPY --from=install-dependencies /opt/app/node_modules/ /opt/app/node_modules/

USER 666

ENTRYPOINT ["node", "/opt/app/app.js"]
