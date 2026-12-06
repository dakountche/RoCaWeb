# RoCaWeb agent (Phase 4b): Coraza WAF + OWASP CRS 4 reverse proxy.
# Replaces the EOL ModSecurity 2.9/Apache agent; Lua validators ported to
# Coraza custom operators (see operators.go).
FROM golang:1.25 AS build
RUN apt-get update && apt-get install -y --no-install-recommends \
    curl unzip ca-certificates \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /src
COPY go.mod go.sum ./
RUN go mod download
COPY *.go ./
RUN CGO_ENABLED=0 go test ./... && CGO_ENABLED=0 go build -o /agent .

# OWASP CRS 4, pinned + checksummed.
ARG CRS_VERSION=4.31.0
ARG CRS_SHA256=95b93a43a0edc115a4cb30a1f136e2be3e770794bdde3f245262245949428307
RUN curl -fsSL -o /tmp/crs.zip "https://github.com/coreruleset/coreruleset/archive/refs/tags/v${CRS_VERSION}.zip" \
    && echo "${CRS_SHA256}  /tmp/crs.zip" | sha256sum -c - \
    && unzip -q /tmp/crs.zip -d /tmp \
    && mv "/tmp/coreruleset-${CRS_VERSION}" /crs \
    && cp /crs/crs-setup.conf.example /crs/crs-setup.conf

FROM gcr.io/distroless/static-debian12:latest
COPY --from=build /agent /agent
COPY --from=build /crs /opt/crs
EXPOSE 8080
ENTRYPOINT ["/agent"]
