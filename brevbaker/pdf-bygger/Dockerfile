# syntax=docker/dockerfile:1

# --- Stage 1: Typst binary + Noto fonts ---
FROM --platform=linux/amd64 debian:trixie-slim@sha256:8aa5a7bf5a1955bddbe7d74fcdd0b91ab30e74362a8b73af672b0481b35b44a0 AS assets
ARG TYPST_VERSION=0.14.2
ARG TYPST_HASH="a6044cbad2a954deb921167e257e120ac0a16b20339ec01121194ff9d394996d"
RUN apt-get update && apt-get install -y --no-install-recommends \
        curl xz-utils ca-certificates fonts-noto-core
WORKDIR /typst
RUN curl -sSLO "https://github.com/typst/typst/releases/download/v${TYPST_VERSION}/typst-x86_64-unknown-linux-musl.tar.xz" \
    && echo "${TYPST_HASH}  typst-x86_64-unknown-linux-musl.tar.xz" | sha256sum -c - \
    && tar -xJf typst-x86_64-unknown-linux-musl.tar.xz --strip-components=1

# --- Stage 2: WeasyPrint, which makes the skjema PDFs ---
# Everything it needs (Python, packages, native libraries, font cache) ends up in /opt/weasyprint and is copied to the final image.
FROM --platform=linux/amd64 cgr.dev/chainguard/wolfi-base:latest@sha256:cfff18f50a493b2187d38f35387a4ba2c906ecbc9fc80c3434fdb526837ed063 AS weasyprint
ARG PYTHON_RELEASE=20261211
ARG PYTHON_VERSION=3.13.18
ARG PYTHON_HASH="611aa9224aa2888f72cb561e68938a16fd6fdfef92a2bbdaee439adf54b61dca"
RUN apk add --no-cache curl pango harfbuzz fontconfig
WORKDIR /opt/weasyprint
RUN curl -sSL -o /tmp/python.tar.gz "https://github.com/astral-sh/python-build-standalone/releases/download/${PYTHON_RELEASE}/cpython-${PYTHON_VERSION}+${PYTHON_RELEASE}-x86_64-unknown-linux-gnu-install_only_stripped.tar.gz" \
    && echo "${PYTHON_HASH}  /tmp/python.tar.gz" | sha256sum -c - \
    && tar -xzf /tmp/python.tar.gz -C /opt/weasyprint \
    && rm /tmp/python.tar.gz
# Install the packages, then remove pip and the parts of Python that WeasyPrint does not use.
COPY containerFiles/weasyprint/requirements.txt /tmp/requirements.txt
RUN /opt/weasyprint/python/bin/python3 -m pip install --no-cache-dir --no-compile --disable-pip-version-check \
        --require-hashes --no-deps --only-binary=:all: -r /tmp/requirements.txt \
    && /opt/weasyprint/python/bin/python3 -m pip uninstall -y -q pip \
    && cd /opt/weasyprint/python \
    && find bin -type f ! -name python3.13 -delete \
    && find bin -type l ! -name python3 -delete \
    && rm -rf include share lib/libpython* lib/libtcl* lib/libtk* lib/tcl* lib/tk* lib/itcl* lib/thread* lib/libncurses* \
    && cd lib/python3.13 \
    && rm -rf ensurepip idlelib tkinter turtle.py turtledemo test unittest pydoc_data _pyrepl config-* sqlite3 dbm curses \
        lib-dynload/_tkinter* lib-dynload/_sqlite3* lib-dynload/_dbm* lib-dynload/_curses* lib-dynload/readline* lib-dynload/_test* lib-dynload/_xxtest* \
    && ! /opt/weasyprint/python/bin/python3 -c 'import pip' 2>/dev/null
# The final JRE image has no package manager, so the native libraries WeasyPrint loads are copied along with
# their dependencies. glibc is skipped: it must match the final image's own dynamic linker.
RUN <<'EOF'
set -eu
mkdir -p /opt/weasyprint/lib
for name in libgobject-2.0.so.0 libpango-1.0.so.0 libpangoft2-1.0.so.0 libharfbuzz.so.0 libharfbuzz-subset.so.0 libfontconfig.so.1; do
    cp -L "/usr/lib/$name" /opt/weasyprint/lib/
    /usr/lib/ld-linux-x86-64.so.2 --list "/usr/lib/$name" >> /tmp/dependencies
done
awk '$2 == "=>" && $3 ~ /^\// && $1 !~ /ld-linux|^lib(c|m|pthread|dl|rt|util|resolv)\.so/ { print $3 }' /tmp/dependencies \
    | sort -u | xargs -I{} cp -L {} /opt/weasyprint/lib/
EOF
COPY containerFiles/weasyprint/fonts.conf /opt/weasyprint/etc/fonts/fonts.conf
COPY containerFiles/fonts/truetype/sourcesans3 /app/typst/fonts/truetype/sourcesans3
COPY --from=assets /usr/share/fonts/truetype/noto /usr/share/fonts/truetype/noto
# Build the font cache, so Noto is not scanned for every PDF. fontconfig ignores the cache if a font directory's mtime changes,
# so the mtimes are fixed here and the final image copies the parent directories from this stage. Fails if other fonts are found.
RUN mkdir -p /opt/weasyprint/cache \
    && find /usr/share/fonts/truetype /app/typst/fonts -type d -exec touch -d "2020-01-01 00:00:00" {} + \
    && FONTCONFIG_FILE=/opt/weasyprint/etc/fonts/fonts.conf fc-cache -f \
    && FONTCONFIG_FILE=/opt/weasyprint/etc/fonts/fonts.conf fc-list : family | grep -q "^Source Sans 3" \
    && ! FONTCONFIG_FILE=/opt/weasyprint/etc/fonts/fonts.conf fc-list : family | grep -vE "^(Source Sans 3|Noto )"
COPY containerFiles/weasyprint/weasyprint-pdfaua /opt/weasyprint/bin/weasyprint-pdfaua
# Use the bundled Python, and check that a PDF can be made.
RUN sed -i '1s|.*|#!/opt/weasyprint/python/bin/python3 -I|' /opt/weasyprint/bin/weasyprint-pdfaua \
    && chmod 755 /opt/weasyprint/bin/weasyprint-pdfaua \
    && echo '<html><body><p style="font-family: Source Sans 3">x</p></body></html>' \
        | env -i /opt/weasyprint/bin/weasyprint-pdfaua > /tmp/smoke.pdf \
    && head -c 5 /tmp/smoke.pdf | grep -q "%PDF-"

# --- Stage 3: Final Runtime
FROM --platform=linux/amd64 europe-north1-docker.pkg.dev/cgr-nav/pull-through/nav.no/jre:openjdk-25-headless@sha256:5a99f5e4d4c7493b2ffaa7243ec828263ba3595babc1928e039fbabcaf2bec95
ENV PATH="/app/typst/:${PATH}"
ENV TZ="Europe/London"

EXPOSE 8080

COPY --from=assets /typst/typst /app/typst/typst
COPY --from=weasyprint /usr/share/fonts/truetype /usr/share/fonts/truetype
# `nice` (fra coreutils) brukes til å starte typst med lavere OS-prioritet enn
# JVM-prosessen. Det sikrer at Ktor/Netty alltid får CPU under høy compile-last,
# slik at /isAlive og /isReady svarer kjapt selv om mange typst-prosesser kjører.
COPY --from=assets /usr/bin/nice /usr/bin/nice
COPY containerFiles/typst /app/typst
COPY --from=weasyprint /app/typst/fonts /app/typst/fonts

COPY --from=weasyprint /opt/weasyprint /opt/weasyprint
ENV WEASYPRINT_CMD="/opt/weasyprint/bin/weasyprint-pdfaua"

COPY --exclude=*pdf-bygger-*.jar build/install/pdf-bygger/lib /app/lib
COPY build/install/pdf-bygger/lib/pdf-bygger-*.jar /app/lib

WORKDIR /app

ENTRYPOINT ["java", "-cp", "/app/lib/*", "no.nav.pensjon.brev.pdfbygger.PdfByggerAppKt"]