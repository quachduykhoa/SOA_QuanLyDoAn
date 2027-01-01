FROM debian:bookworm-slim AS build
RUN apt-get update \
    && apt-get install -y --no-install-recommends ca-certificates curl git unzip xz-utils \
    && rm -rf /var/lib/apt/lists/*

ENV PATH="/opt/flutter/bin:${PATH}" CI=true
RUN git clone --depth 1 --branch 3.47.4 https://github.com/flutter/flutter.git /opt/flutter
RUN flutter config --no-analytics
RUN flutter precache --web

WORKDIR /app
COPY pubspec.yaml pubspec.lock ./
RUN flutter pub get --enforce-lockfile
COPY lib/ lib/
COPY assets/ assets/
COPY web/ web/
RUN flutter build web --release --no-pub --no-web-resources-cdn --dart-define=API_BASE_URL=/api/v1

FROM nginx:stable-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/build/web/ /usr/share/nginx/html/
EXPOSE 80
