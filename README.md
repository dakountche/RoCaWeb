# RoCaWeb — Reverse Proxy based on Contract for Web protection

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](COPYING)
![Java 25](https://img.shields.io/badge/Java-25%20LTS-orange)
![Scala 3.3](https://img.shields.io/badge/Scala-3.3%20LTS-red)
![Play 3.0](https://img.shields.io/badge/Play-3.0-green)

RoCaWeb is a **specification-based Web Application Firewall**: instead of writing
attack signatures by hand, it *learns the normal behaviour* of a web application
from its traffic, generates a per-parameter "contract" (statistical, grammatical
and alignment-based models), and enforces that contract at a reverse proxy.
Requests that deviate from the learned contract are flagged or blocked.

It originated as a research project funded by the French RAPID grant
(*régime d'appui à l'innovation duale*), and descends from the DALI and DIDON
projects on smart contracts for web protection.

---

## Contents

* [Quick start (Docker)](#quick-start)
* [How it works](#how-it-works)
  * [Architecture](#architecture)
  * [Learning workflow](#learning-workflow)
  * [Detection](#detection)
* [Modules and stack](#modules)
* [Configuration](#configuration)
* [Development](#development)
* [Project status and roadmap](#status)
* [Security notes](#security-notes)
* [Documentation and papers](#documentation)
* [Contributing and license](#contributing)

---

<a name="quick-start"></a>
## Quick start (Docker)

Requirements: Docker with the compose plugin, `make`, and ~4 GB of free RAM
(8 GB if you enable all profiles).

```bash
git clone https://github.com/dakountche/RoCaWeb.git rocaweb
cd rocaweb
make up          # = scripts/up.sh: generates docker/.env, builds images, starts the stack
```

`make up` runs in the foreground (Ctrl-C stops the stack); for a detached
start use `./scripts/up.sh -d` instead.

On first run `scripts/up.sh` generates a random `PLAY_HTTP_SECRET_KEY` in
`docker/.env` (git-ignored). Images are built from source by multi-stage
Dockerfiles — no local Java/sbt toolchain is needed.

| Service | URL | Notes |
|---|---|---|
| RoCaWeb Web UI | http://localhost:9001 | learning, profiles, data sources |
| Protected demo app (OWASP Juice Shop) | http://localhost | behind the RoCaWeb agent |
| Agent status | http://localhost/server-status | ModSecurity/Apache status |
| OpenSearch | http://localhost:9200 | `--profile elk` |
| OpenSearch Dashboards | http://localhost:5601 | `--profile elk` |
| WebGoat + second agent | http://localhost:8080/WebGoat | `--profile webgoat` |

Optional services live behind compose profiles:

```bash
make up-elk      # + OpenSearch, Dashboards, Logstash (audit-log ingestion)
make up-all      # + WebGoat and its agent
make down        # stop everything
make logs        # follow logs
```

With the `elk` profile, Logstash tails the agent's ModSecurity audit log and
indexes it into OpenSearch; the Web UI's *Data* page can then list and cluster
those indices directly.

<a name="how-it-works"></a>
## How it works

<a name="architecture"></a>
### Architecture

RoCaWeb has three modules:

* **Learning** (Java 21 / Maven) — clusters captured traffic and learns
  per-parameter contracts with sequence-alignment, grammatical, statistical and
  machine-learning algorithms; emits ModSecurity rules.
* **Web UI** (Scala 3.3 / Play 3.0) — drives the whole learning pipeline and
  manages profiles/rules.
* **Agent** (Coraza WAF + OWASP CRS 4, Go reverse proxy) — enforcing the
  learned contracts through custom Go operators ported from the original Lua
  validators (`docker/agent-coraza/`).

![RoCaWeb architecture](./documentation/images/rocaweb-archi.svg)

*(Editable SVG source: `documentation/images/rocaweb-archi.svg`; the 2015 PNG
figures remain in the same folder as historical artifacts.)*

<a name="learning-workflow"></a>
### Learning workflow

Training data must describe **normal behaviour** (e.g. traffic captured during
functional tests). Learning never runs against production traffic. Sources:

* **PDML captures** — e.g. Wireshark exports of functional-test traffic;
* **OpenSearch indices** — ModSecurity audit logs ingested by Logstash
  (`elk` profile);
* custom sources via the `LogSource` interface in `commons`.

In the Web UI (http://localhost:9001):

1. **Data → sources**: import a PDML file.
   ![Importing PDML](./documentation/images/import.png)
2. Select it and **clusterize**; the result appears under *preprocessed*.
   ![Clusterize](./documentation/images/clusterize.png)
   ![Preprocessed](./documentation/images/preprocessed.png)
3. **Learning**: select the host, visualize the parameter tree.
   ![Visualize](./documentation/images/visualize.png)
4. Select a node (`/path/to/node`) and **Run** a learning job; finished jobs get
   a green border.
   ![Learning job](./documentation/images/learnwebui.png)
5. **Profiles**: download the generated rule and install it as a `.conf` file
   in the agent's rules directory (`docker/agent/rules/`, mounted at
   `/opt/rocaweb/rules`).

Algorithms available (Java implementations, each with a Lua validation
counterpart for the agent):

| Family | Algorithms |
|---|---|
| Sequence alignment | AMAA (developed in this project), CSR, Needleman–Wunsch, Smith–Waterman |
| Grammatical | trie, dictionary methods, probabilistic grammar inference, TokenFinder |
| Statistical | Chebychev inequality, chi-square, character/length distributions |
| Machine learning | Naive Bayes, one-class SVM (ELKI), decision trees (Weka) |

<a name="detection"></a>
### Detection

At the agent, each learned contract becomes a ModSecurity rule chain: statistical
parameters are loaded into `TX.*` variables and a Lua validator
(`validation/src/main/lua/`) decides whether the incoming parameter value fits
the contract. OWASP CRS runs alongside for generic attack coverage.

![Detection phase](./documentation/images/detection.svg)

The engine mode is switchable at runtime (see [Configuration](#configuration)):
`DetectionOnly` (IDS-like, default for demos) or `On` (IPS-like, blocks with 406).

<a name="modules"></a>
## Modules and stack

| Module | Path | Stack |
|---|---|---|
| commons | `commons/` | Java 21, VFS2, OpenSearch REST client, LogSource abstraction |
| learning | `learning/` | Java 21, commons-math3, Weka 3.9, ELKI 0.7.5 |
| webui | `webui/` | Scala 3.3 LTS, Play 3.0 (Pekko), sbt, Bootstrap 3.4 / jQuery 3.7 |
| agent | `docker/agent-coraza/` | Go, Coraza WAF 3.8, OWASP CRS 4.31, contract operators |
| validation | `validation/src/main/lua/` | original Lua validators (reference for the Go port) |
| observability | `docker/opensearch*`, `docker/logstash/` | OpenSearch 2.x, Dashboards 2.x, Logstash 7.10-oss |

Build: Maven multi-module (`commons`, `learning`) + sbt (`webui`, consumes the
Maven artifacts from the local repository). CI: GitHub Actions
(`.github/workflows/ci.yml`), dependency updates via Dependabot.

<a name="configuration"></a>
## Configuration

| Variable | Where | Default | Purpose |
|---|---|---|---|
| `PLAY_HTTP_SECRET_KEY` | `docker/.env` | generated by `scripts/up.sh` | Play session/CSRF secret; **required**, never commit it |
| `SEC_RULE_ENGINE` | environment / `docker/.env` | `DetectionOnly` | `On` = block, `DetectionOnly` = log only, `Off` |

Key files:

* `webui/conf/application.conf` — dev configuration (filters, CSRF, CSP,
  `rocaweb.*` settings);
* `docker/webui/conf/` — configuration mounted over the staged app in Docker
  (hostnames: `opensearch`, `opensearch-dashboards`, `agent-juiceshop`);
* `docker/agent/rules/rocaweb.conf` — demo contract rules;
* `docker/agent/modsecurity/modsecurity.conf` — engine/audit settings;
* `docker/docker-compose.yml` — services, profiles, healthchecks.

<a name="development"></a>
## Development

Requirements: **JDK 25**, **Maven 3.9+**, **sbt** (project pins 1.10.7),
Docker + compose for the stack. Node.js is optional (only needed if you force
sbt's JavaScript engine to Node; the default Trireme engine works without it).

```bash
mvn install -DskipTests     # publish commons + learning to the local Maven repo
cd webui && sbt run         # Web UI in dev mode at http://localhost:9000
```

| Target | Effect |
|---|---|
| `make test` | Java regression suite (ES integration tests skip without a server) |
| `make test-webui` | Scala/Play tests (22 tests: pages, CSRF, path traversal, PDML schema) |
| `make build` | build all Docker images |
| `make up` / `up-elk` / `up-all` / `down` | manage the demo stack |
| `make clean` | clean Maven/sbt outputs |

Test status: the Java suite runs 100 tests; **8 pre-existing failures** (CSR
alignment expectations, cross-validation/Job serialization, XML/JSON parameter
round-trips) are tracked in [`documentation/UPGRADE.md`](documentation/UPGRADE.md)
and tolerated by CI with uploaded surefire reports. To run the Elasticsearch
integration tests, start any ES 5.6–9.x / OpenSearch node on `localhost:9200`.

<a name="status"></a>
## Project status and roadmap

The 2026 modernization (Phases 0–5) is complete: Java 21, JUnit 5, Play 3 /
Scala 3, CSRF/CSP hardening, REST-based OpenSearch client, Colt removal,
agent hardening (non-root, healthchecks, CRS), OpenSearch observability,
multi-stage images and CI. Details and verification results:
[`documentation/UPGRADE.md`](documentation/UPGRADE.md).

Open follow-ups:

* **Phase 4b** — WAF engine migration to Coraza + CRS 4 or ModSecurity v3
  (ModSecurity 2.9 is EOL upstream); requires porting the Lua validators and
  the rule generator.
* Front-end: Bootstrap 5 rewrite, CSP nonces (inline handlers), SRI.
* Fix the 8 pre-existing test failures; relearn demo profiles per application.

<a name="security-notes"></a>
## Security notes

The demo stack ships **demo-grade defaults**: `SecRuleEngine DetectionOnly`,
OpenSearch security plugin disabled (plain HTTP), Juice Shop/WebGoat are
*intentionally vulnerable* apps. For real deployments: set `SEC_RULE_ENGINE=On`
after tuning, enable OpenSearch TLS/auth, supply a strong
`PLAY_HTTP_SECRET_KEY`, and never expose the demo backends publicly.
The historical hardcoded Play secret was removed and must be considered
compromised — rotate it anywhere it was reused.

<a name="documentation"></a>
## Documentation and papers

The `documentation/` folder contains papers, presentations and reports.

### Papers

**Specification-based intrusion detection using Sequence alignment and Data clustering**
* Authors: Djibrilla Amadou Kountche, Sylvain Gombault
* Language: English
* Location: `documentation/papers/writen/fnss2015/`
* Abstract: In this paper, we present our work on specification-based intrusion detection. Our goal is to build a web application firewall which is able to learn the normal behavior of an application (and/or the user) from the traffic between a client and a server.
* Format: PDF, LaTeX

### Presentations

**Specification-based intrusion detection using Sequence alignment and Data clustering**
* Authors: Djibrilla Amadou Kountche, Sylvain Gombault
* Language: English
* Location: `documentation/presentations/fnss2015/`
* Format: PDF, LaTeX

**RoCaWeb: Choix algorithmiques et Questions d'implémentation**
* Author: Djibrilla Amadou Kountche
* Language: French
* Location: `documentation/presentations/jr2015/`
* Format: PDF, LaTeX

### Reports

**Manuel d'utilisation de RoCaWeb**
* Author: Team RoCaWeb
* Language: French
* Location: `documentation/reports/userGuide/`
* Abstract: Dans ce petit guide, nous allons expliquer le fonctionnement de la version courante de Rocaweb. Nous informons dès à présent le lecteur que RoCaWeb est toujours en développement. Il est à la version 3 sur quatre prévues.
* Format: LaTeX

<a name="contributing"></a>
## Contributing and license

Contributions are welcome — see the open follow-ups above and
`documentation/UPGRADE.md` for where help is most useful. Please keep changes
consistent with the surrounding code style (`.editorconfig`) and add tests for
new behaviour.

RoCaWeb is free software under the **GNU General Public License v3** — see
[COPYING](COPYING).
