# RoCaWeb agent: Apache reverse proxy + ModSecurity 2.9 (distro) + OWASP CRS 3.
#
# Phase 4a (roadmap): the archived Torch7 / OSBF-Lua runtime was removed (it was
# not referenced by any configuration). Contract validation stays in the Lua
# SecRuleScript validators mounted at /opt/validation.
# NOTE: ModSecurity 2.9 is EOL upstream; migrating to Coraza/ModSecurity v3
# (which requires porting the Lua validators) is tracked as Phase 4b.
FROM ubuntu:26.04

LABEL maintainer="Djibrilla AMADOU KOUNTCHE <djibrilla.amadoukountche@gmail.com>"

RUN apt-get update && apt-get install -y --no-install-recommends \
    apache2 \
    libapache2-mod-security2 \
    modsecurity-crs \
    curl \
    ca-certificates \
    && rm -rf /var/lib/apt/lists/*

RUN a2enmod rewrite proxy proxy_http proxy_html headers xml2enc lua security2

# Configuration is also bind-mounted by docker-compose; baking it in keeps the
# image usable standalone.
COPY ./apache2 /etc/apache2
COPY ./modsecurity /etc/modsecurity
COPY ./rules /opt/rocaweb/rules
COPY ./server-status/server-status.lua /opt/server-status.lua
COPY ./entrypoint.sh /entrypoint.sh

RUN chmod +x /entrypoint.sh \
    && mkdir -p /var/run/apache2 /var/lock/apache2 /var/log/apache2 /opt/validation \
    && chown -R www-data:www-data /var/run/apache2 /var/lock/apache2 /var/log/apache2

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=15s --retries=3 \
    CMD curl -fsS http://localhost:8080/healthz || exit 1

ENTRYPOINT ["/entrypoint.sh"]
