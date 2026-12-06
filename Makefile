# RoCaWeb developer entry points.
COMPOSE := docker compose -f docker/docker-compose.yml

.PHONY: up up-elk up-all down test test-webui eval demo-rules build clean logs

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

## Reproducible validator quality report (precision/recall/F1).
eval:
	mvn -q -pl evaluation -am install -DskipTests
	mvn -q -pl evaluation exec:java -Dexec.mainClass=com.rocaweb.evaluation.EvaluationHarness -Dexec.args="--seed 42 --samples 500 --out evaluation-report.md"

## Regenerate the demo WAF contract from docker/agent-coraza/training/.
## Fails if any learned contract would reject its own training values.
demo-rules:
	mvn -q -pl learning -am install -DskipTests
	mvn -q -pl learning exec:java -Dexec.mainClass=com.rocaweb.learning.tools.DemoProfileGenerator -Dexec.args="docker/agent-coraza/training docker/agent-coraza/rules/rocaweb.conf"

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
