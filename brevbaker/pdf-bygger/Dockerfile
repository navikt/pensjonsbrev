# syntax=docker/dockerfile:1

# --- Stage 1: Typst binary + Noto fonts ---
FROM --platform=linux/amd64 debian:trixie-slim AS assets
ARG TYPST_VERSION=0.14.2
ARG TYPST_HASH="a6044cbad2a954deb921167e257e120ac0a16b20339ec01121194ff9d394996d"
RUN apt-get update && apt-get install -y --no-install-recommends \
        curl xz-utils ca-certificates fonts-noto-core
WORKDIR /typst
RUN curl -sSLO "https://github.com/typst/typst/releases/download/v${TYPST_VERSION}/typst-x86_64-unknown-linux-musl.tar.xz" \
    && echo "${TYPST_HASH}  typst-x86_64-unknown-linux-musl.tar.xz" | sha256sum -c - \
    && tar -xJf typst-x86_64-unknown-linux-musl.tar.xz --strip-components=1

FROM --platform=linux/amd64 eclipse-temurin:25-jre AS skjema-poc
COPY containerFiles/weasyprint/requirements.txt /tmp/weasyprint-requirements.txt
RUN apt-get update && apt-get install -y --no-install-recommends python3-venv libpango-1.0-0 libpangoft2-1.0-0 libharfbuzz-subset0 fonts-liberation \
    && rm -rf /var/lib/apt/lists/* \
    && python3 -m venv /opt/weasyprint \
    && /opt/weasyprint/bin/pip install --no-cache-dir -r /tmp/weasyprint-requirements.txt
COPY containerFiles/weasyprint/weasyprint-pdfaua /app/weasyprint/weasyprint-pdfaua
ENV WEASYPRINT_CMD="/app/weasyprint/weasyprint-pdfaua"
ENV PATH="/opt/weasyprint/bin:${PATH}"
ENV PATH="/app/typst/:${PATH}"
ENV TZ="Europe/London"
EXPOSE 8080
COPY --from=assets /typst/typst /app/typst/typst
COPY --from=assets /usr/share/fonts/truetype/noto /usr/share/fonts/truetype/noto
COPY containerFiles/typst /app/typst
COPY containerFiles/fonts /app/typst/fonts
COPY --exclude=*pdf-bygger-*.jar build/install/pdf-bygger/lib /app/lib
COPY build/install/pdf-bygger/lib/pdf-bygger-*.jar /app/lib
WORKDIR /app
ENTRYPOINT ["java", "-cp", "/app/lib/*", "no.nav.pensjon.brev.pdfbygger.PdfByggerAppKt"]

# --- Stage 2: Final Runtime
FROM --platform=linux/amd64 europe-north1-docker.pkg.dev/cgr-nav/pull-through/nav.no/jre:openjdk-25-headless
ENV PATH="/app/typst/:${PATH}"
ENV TZ="Europe/London"

EXPOSE 8080

COPY --from=assets /typst/typst /app/typst/typst
COPY --from=assets /usr/share/fonts/truetype/noto /usr/share/fonts/truetype/noto
# `nice` (fra coreutils) brukes til å starte typst med lavere OS-prioritet enn
# JVM-prosessen. Det sikrer at Ktor/Netty alltid får CPU under høy compile-last,
# slik at /isAlive og /isReady svarer kjapt selv om mange typst-prosesser kjører.
COPY --from=assets /usr/bin/nice /usr/bin/nice
COPY containerFiles/typst /app/typst
COPY containerFiles/fonts /app/typst/fonts

COPY --exclude=*pdf-bygger-*.jar build/install/pdf-bygger/lib /app/lib
COPY build/install/pdf-bygger/lib/pdf-bygger-*.jar /app/lib

WORKDIR /app

ENTRYPOINT ["java", "-cp", "/app/lib/*", "no.nav.pensjon.brev.pdfbygger.PdfByggerAppKt"]