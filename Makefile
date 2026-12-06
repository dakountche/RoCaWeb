# RoCaWeb developer entry points.
COMPOSE := docker compose -f docker/docker-compose.yml

.PHONY: up up-elk up-all down test test-webui build clean logs

## Start the default stack (Juice Shop + agent + web UI); generates docker/.env.
up:
	./scripts/up.sh

## Default stack plus the OpenSearch/Dashboards/Logstash observability profile.
up-elk:
	./scripts/up.sh --profile elk

## Everything, including the WebGoat profile.
up-all:
	./scripts/up.sh --profile elk --profile webgoat

down:
	$(COMPOSE) --profile elk --profile webgoat down

## Java regression suite (ES integration tests skip without a server).
test:
	mvn test

## Web UI Scala tests (requires commons+learning in the local Maven repo).
test-webui:
	mvn -q install -DskipTests
	cd webui && sbt test

## Build all images (webui is multi-stage; no local sbt needed).
build:
	$(COMPOSE) --profile elk --profile webgoat build

logs:
	$(COMPOSE) logs -f --tail=100

clean:
	mvn clean
	cd webui && sbt clean
	rm -f docker/webui/rocaweb-web-user-interface-*.tar.xz
