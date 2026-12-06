ROADMAP STATUS (2026-12-06): Phases 0-5, follow-up batches 1-5 and the learning-module TODO phases A-D executed and verified. Open follow-ups:
- SRI for any future CDN-hosted assets; tighten CSP frame-src.
- Review the remaining stale dependabot branches (ES client 9.5.7, logstash 9.5.7, temurin-27, sbt 2.x, maven-minor-patch group): all superseded by deliberate decisions, safe to close.

Follow-up batch 1 — security & correctness quick wins — DONE (2026-12-06)
[x] XXE hardening: new com.rocaweb.commons.utils.SecureXml (disallow-doctype-decl + external entities off) wired into PDMLReader (JDOM SAXBuilder + SAXParserFactory), XMLConfigurator (hardened DocumentBuilder via configuration2 setDocumentBuilder), PDMLTinyChecker (SchemaFactory/Validator ACCESS_EXTERNAL_* blocked). The shared static SAXBuilder cache (not thread-safe) replaced by per-call hardened builders.
[x] Path-traversal hardening: new webui SafePaths (requireFileName / requireSafeRelative) applied to removeInput, removePreprocessed, TreeViews.importNewTreeView/getNodeContent, ProfileModel.getRuleContent; upload filenames sanitized to their base name.
[x] Upload robustness: Files.move (cross-filesystem) instead of renameTo; thread-safe DateTimeFormatter with 24h HH instead of shared SimpleDateFormat with 12h hh.
[x] Durability: ProfileModel persists a profiles.json index (rule text + VFS root URL) and reloads via StoredContract (Contract subclass overriding generateRule/getFileObject); LearningModel persists jobs.json incl. new error status (failJob).
[x] Concurrency: ProfileModel/LearningModel/TreeViews state access synchronized; snapshots for reads.
[x] Async learning: Learning.launchNewJob submits to a fixed thread pool (2) with ApplicationLifecycle shutdown hook; failures mark the job error instead of killing the request thread.
[x] Dead external service removed: Rocaweb's hardcoded http://sein.rocaweb.com:8085 Dynamic/remote-fetch mechanism replaced by local VFS-backed methods (getClusterized/getProfile overloads).
[x] Tests added: XXEProtectionTest (commons: external entity, entity expansion, doctype rejection, valid PDML still parses), SafePathsSpec, PDMLTinyChecker XXE case, removeInput traversal case, StatePersistenceSpec (profiles + jobs round-trips).
VERIFIED (2026-12-06): Java suite 104 tests / same 8 pre-existing failures / 0 errors (4 new XXE tests pass); webui suite 33/33 pass (11 new tests). ProfileModel.init rebinds per working directory so tests and multiple apps stay isolated.

Follow-up batch 2 — make the science trustworthy — DONE (2026-12-06): all 8 historical test failures resolved
Root causes found (code bugs, not just stale tests):
[x] CSR scoring bug: substringReward returned 3*(L-1) unconditionally, i.e. -3 on every non-contiguous cell, distorting all scores/alignments. Restored the documented intent (reward 0 when contiguity is 0). The old gapped test constants were additionally non-optimal under the configured parameters (mismatch=0 makes gaps never pay); replaced with verified behavior.
[x] Serialization round-trip bug: serializers emit simple algorithm names but Algorithms.getAlgo only resolved FQCNs, so deserialize(serialize(x)) threw NPE. getAlgo now resolves simple names against the algorithm packages; createAlgorithm throws IllegalArgumentException instead of NPE for unknown names.
[x] Wrong test properties: raw fixture-JSON equality against a normalizing serializer (fills defaults, re-wraps nested params) replaced by semantic round-trip assertions (k/ratio/shuffle, algorithm classes, per-algorithm config, flat base fields verbatim, nested alignment values).
[x] Stale fixture constant: CrossValidationTest expected k=5 while cv.json defines k=10; assertion corrected (and swapped assertEquals argument orders fixed).
[x] XML/JSON equivalence tests compared an NW-specific example (nw.json, casse=true) against the XML default config; added overridable getXmlJsonConfig() so the equivalence check uses default.json (the true mirror) while algorithm-specific tests keep nw.json.
[x] New scientific invariants: CSR alignment equal-length/gap-stripping invariants, independent score recomputation (match/mismatch/gap + 3*(L-1) per contiguous-run cell), and a book-parameter test proving the contiguous "two" substring is aligned and rewarded when gaps pay.
VERIFIED: Java suite 106 tests / 0 failures / 0 errors; webui suite 33/33.
REMAINING (group 2 follow-up): none — property-based alignment tests and demo-profile relearning shipped in follow-up batch 5; the reproducible evaluation harness shipped in follow-up batch 3 and was extended in learning phases C-D and batch 5.

Follow-up batch 5 — learning follow-ups closed — DONE (2026-12-06), commits 57c0dff / e6fcc50 / 4ac9e6d / 33fc237 + cleanup
[x] Demo contract profiles relearned from a documented corpus (docker/agent-coraza/training/, parameters email/password/q) via DemoProfileGenerator + `make demo-rules`; contracts verified to accept their own training values; regexes anchored; ICD emitted only with full training coverage. Live smoke: normal traffic logs nothing; anomalies fire the expected contracts (see the Phase 4b note).
[x] Two correctness bugs found by the relearn and fixed: (1) separator normalization treated every non-alphanumeric as interchangeable ('@' became '.' in emails, regex coverage 0/40) — now restricted to an equivalence class (default '-'/'_'), structural separators preserved; (2) learned length threshold margin was on the wrong side of the validate inequality (×1.1 rejected the longest training values) — now ×0.9, coverage 40/40; LengthUtils shared-static race removed.
[x] Property-based alignment invariant tests: AlignmentPropertyTest, ~1500 seeded generative cases — NW equal-length/gap-stripping/independent score recomputation/symmetry/determinism/gap-free self-alignment across 4 scoring parameter sets; AMAA input coverage and determinism on random sets.
[x] Harness extended to the quality-3sigma and tokens-membership families (mirroring the Go rocawebQuality/rocawebTokens operators); all 6 gated families precision/recall/F1 = 1.0.
[x] Dead code removed: CommonConfiguration.DEFAULT_MODSECURITY_RULES_DIR + getModSecurityInstallDir (Lua era, zero usages), SmartContract (empty toLua stub, zero usages); ElasticLogSource comment updated to the Native/Coraza audit-format lineage.
[x] Stale dependabot branch deleted: origin/dependabot/maven/org.apache.logging.log4j-log4j-api-2.15.0 (pom at 2.26.1).
VERIFIED (2026-12-06): Java suite 165 tests / 0 failures; webui suite 33/33; live agent smoke with the relearned profile.

Batch 6 — code review follow-ups (factorisation, quality, AMAA performance) — DONE (2026-12-06)
6a — alignment correctness + performance (commit 153906b):
[x] Confirmed bug fixed: removeEmptyColunms skipped consecutive all-gap columns ({¤¤¤x,¤¤¤y} -> {¤x,¤y}); replaced by LearningUtils.stripAllGapColumns (single O(rows*width) pass).
[x] AMAA: local AlignmentState replaces 8 transient fields (re-entrant, no stale-state leak); input dedup; unified strict-> tie-break; empty input returns empty (was NPE); DP-only alignmentScore selection with traceback for the winner only.
[x] NeedlemanWunsch: BigDecimal exact-equality traceback (silent-break hazard for fractional scores) -> double + relative epsilon; O(L^2) insert(0) -> append + O(L) reverse; raw double[][] DP with hoisted scoring params (charSimilarity single source of truth); RealMatrix API kept as no-copy wrapper; matrix reused when the pair is unchanged.
[x] SmithWaterman stale-matrix reuse fixed; CSR stale contiguity-matrix reuse fixed; runByFunctionName null -> IllegalArgumentException; alignAllTheSequencesToTheLongest no longer mutates the caller's list; seeded random-pairing variant.
[x] Benchmarks (warm, JDK25, baseline 5dd7f04): 60 unique passwords 83 -> 57.5 ms/run (1.44x); duplicate-heavy capture (60 values/10 unique) 19 -> 1 ms/run (19x); 30 email-like values 30-50 chars 54 -> 19 ms/run (2.8x).
[x] AlignmentRegressionTest: 12 cases (gap columns, DP/traceback score consistency incl. fractional+special chars, instance reuse, immutability, dedup, empty input).
6b — factorisation & quality:
[x] Contract.validate default refused explicitly (was silent false = "everything anomalous"); Tokens.validate implements case-insensitive membership matching the Go rocawebTokens operator.
[x] Rule counters encapsulated: Format.ruleCount (public static long) and RocawebFormat.ruleId (static int) -> instance-scoped AtomicLong/AtomicInteger (thread-safe under parallel learning); modSecurityPhaseID -> constant.
[x] FSManager: global class-level lock removed from all operations except lazy manager init (VFS is thread-safe); the lock serialized all file IO against Phase-B parallelism.
[x] AbstractAlgorithmParameters.loadConfig(null) keeps defaults (was NPE; inconsistent subclass guards).
[x] Regex.generateBRE: O(1) seen-position membership + tracked last position (was List.contains/get), precomputed gap string, direct appends instead of per-char concatenation.
[x] printStackTrace -> log4j (Utils, FSManager, Job, WekaEvaluation, ModSecurityFormat); System.out -> logger (AbstractContractBasedClassifier); dead commented code removed; stale ServiceLoader TODO removed.
6c — webui quality (C7):
[x] RocawebController var fields -> val (constructor params + 5 model fields; no reassignments anywhere).
[x] IO-bound endpoints in PDMLCrud/Preprocess/Profile -> Action.async on a dedicated blocking pool (4 threads, ApplicationLifecycle stop hook injected through the base controller); 18 endpoints converted, route specs cover them.
[ ] JSON error envelope deferred to webui-plan W4 (payload-shape change must ship with the frontend update).
VERIFIED (2026-12-06): Java suite 180 tests / 0 failures; webui suite 33/33; demo-rules regenerated byte-identical after 6a/6b; harness 6 gated families P/R/F1 = 1.0.

A10 — remaining AMAA performance levers — DONE (2026-12-06)
[x] Parallel pair scoring (opt-in): AMAA scores candidate pairs through the Phase-B LearningExecutor when parameters.parallelism > 1 (default 1 = unchanged). CHUNKED design: one aligner copy + one task per contiguous chunk, merged in order — per-pair tasks were measured 3-5x SLOWER than sequential (a ~5us job cannot amortize FutureTask/queue overhead); chunks keep output bit-identical (parallelScoringMatchesSequential test, 2 alphabets x 3 corpora). Batches < 32 pairs stay sequential (overhead threshold).
[x] Benchmarks (warm, 8 cores): 60 passwords p1=9ms / p4=9ms (neutral); 30 email-like 30-50 chars p1=18ms / p4=13ms (1.4x); 120 passwords p1=25ms / p4=23ms. Ceiling is Amdahl: the progressive library loop is inherently sequential and early batches are below the threshold; only the initial n^2/2 phase and late iterations parallelize.
[x] Pairwise score cache: EVALUATED AND REJECTED — within one run every scored pair is distinct (library rows evolve each iteration); the only repeated pair is the winner's, already covered by NeedlemanWunsch.align's matrix reuse. Documented in AMAA.scorePairs javadoc.
[ ] Banded DP (Ukkonen): DEFERRED — with general match/mismatch/penalty scoring an optimal path can leave any fixed band, and verifying optimality requires the full DP (defeats the purpose). Correctness risk for contract generation outweighs the gain at current value lengths; the DP is already allocation-free.

Learning-module TODO phases A-D — DONE (2026-12-06), commits 9a0ddf3 / 670fa0c / 1b91514 + phase D
Phase A — stubs & correctness:
[x] WekaEvaluation.getClassification(): Weka summary + per-class details + confusion matrix (was an auto-generated null stub).
[x] AMAA tie-break: strict > keeps the earliest equal-scoring candidate (deterministic); tie-heavy determinism test added.
[x] randomlyGenerateParamValues: base refuses explicitly; AttributeLengthParameters randomizes the threshold; MultipleAlignmentParameters delegates to the pair params; Experience skips unsupported families instead of crashing.
[x] Test debt: DecisionTreeTest derives the negative-set size from the dataset; AttributeCharacterDistributionTest replaced print-only cases with real assertions (bin invariants, probabilities, normal/skewed validation).
Phase B — extensibility:
[x] Format.getFormater: ServiceLoader discovery (META-INF/services) with per-formatter aliases; historical aliases and default fallback preserved; test-classpath DummyFormat proves extensibility.
[x] LearningExecutor abstraction (sequential + fixed pool) behind per-file learning tasks; parallelism parameter (default 1 = historical behavior); tasks run on isolated algorithm instances with rebuilt parameters (parameters carry mutable aligners); results merged in file order so parallel output == sequential output. No Spark/MapReduce (deliberate decision).
Phase C — clustering & preprocessing:
[x] AbstractELKIAlgorithm: shared feature extraction (normalized length + character-class frequencies) + in-memory ELKI database construction.
[x] DBSCANClusterer: embedded ELKI 0.7.5 DBSCAN (Euclidean, epsilon 0.25, minPts 2); DBIDs mapped to rows via relation order; noise kept as singleton clusters; tiny inputs fall back to one cluster; deterministic partition.
[x] Preprocessing.createCluster (both overloads) delegates to DBSCAN (were empty-set stubs).
[x] Separator normalization: mixed separator characters unified to the dominant one before AMAA alignment (deterministic tie-break); single-separator fixtures unchanged.
[x] Harness: gated clustered-length family (planted traffic groups, DBSCAN partition, per-cluster Chebychev contracts, centroid routing).
Phase D — structural inference & binning:
[x] StructuralInference: k-TSS (k-testable string set) grammatical inference (Garcia & Vidal); StructuralGrammar implements Validation (exact membership); StructuralInferenceParameters (k/minCount/regexDepth) with JSON config; simple-name registry resolution; javadoc examples + AMAA comparison filled (the three StructuralInference TODOs).
[x] StructuralContract: sound bounded regex emission — prefix-constrained positions (first min(regexDepth, k-1)) + alphabet tail + memorized short words; true superset of the language (no false positives). Per-position classes beyond the prefix region are NOT sound (k-TSS recombination shifts characters to new positions and loops beyond training lengths) — documented.
[x] AMAA(NeedlemanWunsch, MultipleAlignmentParameters) constructor order fixed (parameters before pair aligner; previously NPE without a config file).
[x] Freedman-Diaconis binning selectable on the ICD model (setBinning("fd"); default fixed6 for rule compatibility; degenerate distributions fall back to fixed6); AttributeCharacterDistribution pass-through; the FD TODO javadoc resolved.
[x] Harness: gated chardist-fd family + report-only strategy comparisons (k-TSS vs AMAA on a shared labelled corpus; fixed6 vs FD on jittered traffic) in make eval.
VERIFIED (2026-12-06): Java suite 149 tests / 0 failures; all 4 gated families precision/recall/F1 = 1.0. Comparisons: k-TSS 1.0/1.0 vs AMAA precision 1.0 / recall 0.982 (9 novel-combination anomalies slip through the positional regex); fixed6 1.0/1.0 vs FD precision 0.988 / recall 1.0 on jittered traffic. Agent DetectionOnly smoke unchanged (normal 200; SQLi logged via CRS 942100/949110 + contract id 2).

Dependency upgrade stages 1-3 — DONE (2026-12-06), commits 77bcdb5 / 989bad2 / deac388 / a0144dc
Stage 1 (patches/minors): log4j 2.24.3→2.26.1; gson 2.13.2→2.15.0 (pom + webui); aliasi-lingpipe 4.1.0→4.1.2-JL1.0; EOL commons-collections 3 removed (single ArrayIterator use → JDK iteration); sbt 1.10.7→1.13.1 (stays 1.x: Play 3.0 plugins are sbt 1.x; sbt 2.x incompatible); maven compiler 3.16.0 / source 3.4.0 / javadoc 3.12.0 / dependency 3.11.0 / antrun 3.2.0. Verified 106 Java + 33 webui.
Stage 2 (LTS): Java 21→25 LTS (release flag, enforcer [25,), CI setup-java 25, maven:3.9-eclipse-temurin-25 + sbtscala/scala-sbt:eclipse-temurin-25.0.5.1_2_1.13.1_3.3.9 + temurin:25-jre). Scala stays 3.3.9 LTS (3.3 is still the LTS line; JDK 25 fixes backported; compile probe green). Verified: suites on JDK 25, multi-stage image builds, container reports OpenJDK 25 LTS.
Stage 3 (majors): JUnit 5.14.5→6.1.3; commons-math3 (dormant)→Hipparchus 4.1 (maintained successor; API moves: TestUtils→InferenceTestUtils, random.EmpiricalDistribution→stat.fitting.EmpiricalDistribution, KS test→KolmogorovSmirnovTest); ES REST client 8.19.26→9.5.7 paired with OpenSearch 2.19.8→3.10.0 / Dashboards 3.10.0. Verified: 106 Java tests (JUnit 6 + Hipparchus), ElasticLogSourceTest 5/5 vs live OS 3.10, webui 33/33 + container listing OS3 indices, Logstash→OS3 ingestion.
Deliberately not upgraded: Scala 3.10.x (non-LTS), Play 3.0.12 (latest), sbt 2.x (plugin ecosystem), ELKI 0.7.5 (newest on Central), Guava/lang3/io/compress/configuration2/vfs2/cli/jaxen/jdom2/Weka/trie4j (already current).

Phase 4b — WAF engine migration — DONE (2026-12-06)
[x] ModSecurity 2.9/Apache agent replaced by a Coraza WAF 3.8.1 Go reverse proxy (docker/agent-coraza/, Apache-2.0) with OWASP CRS 4.31.0 (pinned zip + SHA256 in the Dockerfile); distroless runtime, non-root (uid 33 to match the shared log dir), /healthz probe, SEC_RULE_ENGINE env.
[x] The four Lua validators ported to Coraza custom operators (rocawebLength / rocawebQuality / rocawebTokens / rocawebCharDist) with the same semantics (lowercase + HTML-entity decode, TX model variables); Go unit tests cover each operator.
[x] Rule generator (ModSecurityFormat) emits operator rules instead of SecRuleScript; demo rules converted; explicit deny actions on chains (CRS 4 owns the phase-2 SecDefaultAction; Coraza forbids duplicates).
[x] Engine fixes found during verification: Host header must be added explicitly (Go keeps it outside r.Header; CRS 920280), body phases need ProcessRequestBody/ProcessResponseBody after reading, root-relative Include paths with WithRootFS, crs-setup.conf instantiated from .example.
[x] Old docker/agent (Apache/ModSecurity 2.9) and docker/webgoat/waf-config removed; validation/src/main/lua kept as the reference for the port.
VERIFIED live: On mode normal=200, contract violation=406 (ported operator), SQLi=403 (CRS 942100 libinjection); DetectionOnly abnormal=200 with audit entry; Coraza Native audit log parsed by the existing Logstash pipeline into OpenSearch (index doc count grew); Go tests green in image build.

Phase 2 front-end — DONE (2026-12-06)
[x] Bootstrap 3.4.1 -> 5.3.9 (bundle incl. Popper); navbar/pull-*/btn-default/modal attributes migrated; BS3 form-class compat shim for jsonform in main.css.
[x] CSP nonces: play.filters.csp.nonce enabled, script-src 'self' 'nonce-...'; all inline onclick handlers (10) replaced by data-action/data-arg + delegated binder (public/js/rocaweb/handlers.js); Play injects nonces into remaining inline <script> blocks.
[x] Google Fonts request removed: Roboto variable font self-hosted (public/fonts/roboto-latin.woff2 + fonts.css); no third-party requests remain, so no SRI needed.
VERIFIED: webui sbt tests 33/33; multi-stage image builds; container serves with nonce CSP header (browser check: see below).

Evaluation harness — DONE (2026-12-06)
[x] New Maven module evaluation/: seeded, reproducible harness generating labelled normal/abnormal traffic per learned model and running the real Java validators; reports precision/recall/F1/accuracy (markdown, --seed/--samples/--out); make eval; JUnit quality gates (recall>=0.95, precision>=0.90) + determinism test.
[x] Harness uncovered a SECOND inverted validator: IdealisedCharacterDistribution.validate returned chiSquareTest(...) directly (true = rejected = anomalous) against the Validation contract (true = normal) — negated. Together with the Chebychev fix, both statistical validators now agree with the Lua/Go ports.
[x] Documented model scope: the ICD chi-square model compares distribution shape (binned sorted counts); uniform-random payloads are out of its design scope (CRS + other families cover them); harness anomalies are skewed/long values accordingly.
VERIFIED: 108 Java tests 0 failures; harness report precision/recall/F1 = 1.0000 for both families (seed 42, 500 samples/class); evaluation-report.md generated.

Phase 0 — security and build blockers (days, not weeks) — DONE (2026-12-06)
[x] Log4j 2.8 → 2.24.3 in the parent pom dependencyManagement (SLF4J/Logback unification deferred to Phase 2).
    Also fixed invalid log4j2.xml configs (three <Root> loggers → one) in learning/src/main/resources and learning/src/test/resources; the old config made Log4j2 fall back to defaults at webui startup.
[x] Remove sun.misc.IOUtils from webui PDMLCrud.scala (unused import; java.nio.file.Files already in use).
[x] Fix the webui build mismatch: deleted webui/pom.xml and removed the webui module from the parent pom; sbt is the single webui build.
[x] Remove committed binaries: docker/webui/*.tar.xz and docker/hackazon/hackazon-master.zip deleted.
    - Hackazon: Dockerfile now fetches pinned commit 4e8197ec (rapid7/hackazon) with SHA256 verification.
    - WebUI: docker/webui/build.sh builds the tarball from source (mvn install + sbt dist); build.sbt pins packageName/executableScriptName; artifact paths bumped 0.1-SNAPSHOT → 1.0.0-SNAPSHOT in Dockerfile/compose.
[x] Hardcoded secret removed from docker/webui/conf/application.conf (and dev conf): play.http.secret.key = ${?PLAY_HTTP_SECRET_KEY}; compose requires the env var; scripts/up.sh generates a random docker/.env on first run. The old secret must be considered compromised — rotate it anywhere it was reused.
[x] Base images pinned: agent ubuntu:latest → ubuntu:22.04 (sudo \ typo fixed, python-* → python3-*); hackazon debian:latest → debian:stretch + archive.debian.org sources; webui openjdk:8 → eclipse-temurin:8-jre.
    NOTE: deviation from the original draft — temurin:8-jre instead of 21-jre, because Play 2.6 only supports Java 8. The Java 21 runtime lands with the Play 3 upgrade in Phase 2.
[x] Compose `public` network is now project-local (external: false); no manual `docker network create` needed. scripts/up.sh wraps `docker compose up`.
[ ] Remaining: rotate the leaked secret in any external deployment; CI workflow to enforce all of the above (Phase 5).
Phase 1 — Java/Maven/dependency modernization — DONE (2026-12-06)
[x] Java 8 → 21 LTS: maven.compiler.release=21; animal-sniffer REMOVED (the release flag already guarantees API compatibility; no official Java 21 animal-sniffer signature exists).
[x] Maven plugins updated: compiler 3.15.0, surefire 3.6.1, jar 3.5.1, source 3.3.1, javadoc 3.11.3 (doclint=none for legacy HTML), gpg 3.2.8, dependency 3.10.0, antrun 3.1.0, sonar 5.9.0 (new groupId org.sonarsource.scanner.maven). maven-enforcer-plugin 3.7.0 requires Maven 3.9+ / Java 21+; obsolete <prerequisites> and jdk8 profile removed.
[x] JUnit 4.12 → JUnit 5 (5.14.5 via junit-bom): 27 test files migrated. Two JUnit4→5 behavioral fixes: @Test on abstract superclass methods is NOT inherited by overrides in JUnit 5 — re-annotated overrides in AlgorithmParametersTest and GlobalAlignmentTest; LearningData (main code!) used JUnit assertNotNull → java.util.Objects.requireNonNull.
[x] Mockito 1.9.5: REMOVED — unused anywhere in the codebase (add mockito-core 5.x when actually needed).
[x] Dependency bumps (verified against Maven Central):
    Guava 21 → 33.8.0-jre; Gson 2.8.0 → 2.13.2; jsoup 1.8.3 → 1.24.1
    Netty 4.1.16 → 4.1.141.Final via netty-bom import (4.1 line kept for ES 5.6 transport compatibility)
    commons-lang3 3.1 → 3.22.0, commons-io 2.5 → 2.22.0, commons-compress 1.10 → 1.28.0
    commons-collections 3.2.1 → 3.2.2; commons-vfs2 2.1 → 2.10.0; jdom2 2.0.6 → 2.0.6.1; commons-cli 1.4 → 1.11.0; trie4j 0.9.6 → 0.9.10
    commons-httpclient 3.1: REMOVED — unused (no HttpClient 5 migration needed)
    commons-configuration 1.10 → commons-configuration2 2.15.1: XMLConfigurator/CommonConfiguration migrated (Configurations().xml builder, generic HierarchicalConfiguration<?>); commons-beanutils 1.11.0 added explicitly (was transitive via configuration 1.x)
    jaxen 1.1.6 → 2.1.0; Weka 3.9.2 → 3.9.7
    ELKI 0.7.1 → 0.7.5 (0.8.x is NOT published to Maven Central; keep/remove decision stays in Phase 3)
    Colt 1.2.0: KEPT for now — replacement touches core alignment algorithms; deferred to Phase 3 as planned there. Works fine on Java 21.
    Fixed commons-lang 2.x imports (HashCodeBuilder) in SimpleCharacter/ExtendedCharacter → lang3 (lang2 was transitive via configuration 1.x).
[x] OWASP dependency-check-maven 12.2.2 added (run: mvn dependency-check:check); .github/dependabot.yml for Maven + Docker images.
[x] webui toolchain kept buildable against Java 21 modules: Scala 2.12.3 → 2.12.20, sbt 1.0.2 → 1.10.7, gson 2.5 → 2.13.2, runtime image eclipse-temurin:21-jre. Play stays 2.6 until Phase 2. Fixes needed:
    - scala-xml eviction conflict: libraryDependencySchemes VersionScheme.Always in project/plugins.sbt (meta-build!)
    - useCoursier := false (Coursier doesn't fall back to Central for artifacts whose POMs are in the local file:// m2 repo)
    - Guice 4 cglib on JDK 16+: --add-opens java.base/java.lang=ALL-UNNAMED via JAVA_OPTS in the Dockerfile and webui/.jvmopts for sbt run. Remove in Phase 2.
Verification (2026-12-06): mvn clean install on JDK 21 BUILD SUCCESS; test suite 95/95 tests discovered, per-class counts IDENTICAL to the JDK 8 baseline, same 8 pre-existing failures, 0 errors; webui sbt dist + Docker image + container smoke test on Java 21: Application started (Prod), HTTP 200, zero exceptions.
Phase 2 — webui (Play/Scala) — CORE DONE (2026-12-06); front-end modernization partly deferred
[x] Play 2.6.6 → Play 3.0.12 (org.playframework, Pekko) on Scala 3.3.9 LTS, Java 21. Direct migration (no 2.9 stepping stone needed).
[x] Tests FIRST: webui/test now has 22 tests (page rendering, JSON endpoints, CSRF enforcement, PDML path-traversal rejection, PDML schema validation). Baseline 15/15 green on Play 2.6 before migration; 22/22 green on Play 3 after.
[x] Scala 3 syntax migration: lambda parameter parentheses, explicit Request types for Action overload resolution, no any2stringadd (e.toString), procedure syntax → : Unit, empty-paren method calls, per-class play.api.Logger instances (the Logger object lost its logging methods in Play 3).
[x] javax.inject → jakarta.inject; removed dead play.mvc.Http.Request._ and play.api.Play imports.
[x] scala.collection.JavaConversions/JavaConverters → scala.jdk.CollectionConverters (ESModel .asScala.toList).
[x] play.crypto.secret → play.http.secret.key (Phase 0); obsolete application.global and play.plugins removed.
[x] frameOptions ALLOW-FROM → SAMEORIGIN + CSP frame-ancestors; CSP moved from deprecated SecurityHeadersFilter.contentSecurityPolicy to play.filters.csp.CSPFilter with explicit directives (Play 3 defaults are Google Strict CSP and would break the current UI).
[x] CSRF bypass removed. Token stored in PLAY_CSRF_TOKEN cookie (play.filters.csrf.cookie.name); public/js/csrf.js attaches it as Csrf-Token header to all state-changing $.ajax calls. Verified live: POST with token 200, without 403. NOTE: Play only runs the CSRF check when Cookie/Authorization headers are present (protectHeaders) — tests must send a Cookie header.
[x] Play 3 enables NO filters by default: play.filters.enabled set explicitly (CSRF, SecurityHeaders, AllowedHosts, CSP) in BOTH webui/conf and docker/webui/conf.
[x] Upload validation hardened: PDMLTinyChecker swallowed all validation errors (always returned true) → now rejects invalid files. Fixed conf/xsd/pdml-schema.xsd which was UNPARSEABLE (documentation paste artifacts: leading whitespace + '|' margin markers + duplicate 'show' attribute). Synced fixed xsd into docker/webui/conf/xsd.
[x] sbt-plugin 3.0.12, scalatestplus-play 7.0.2; sbteclipse plugin removed (dead). Guice 4 --add-opens workaround removed (Dockerfile JAVA_OPTS, .jvmopts, Test/javaOptions).
[x] Front-end: jQuery 3.2.1 → 3.7.1 (official checksum verified), duplicate copies (jquery.min.js, jquery-1.11.3.min.js) deleted; Bootstrap 3.3.7 → 3.4.1 (final BS3, XSS fixes). jquery-ui 1.12.1 already jQuery-3 compatible.
[x] Docker deployment conf repaired: docker/webui/conf/routes was stale (referenced com.rocaweb.controllers.Application, which no longer exists) → synced; play.i18n.langs string → list; missing rocaweb.* config block added with docker hostnames; logback.xml synced.
Verification: sbt test 22/22; sbt dist + Docker image on eclipse-temurin:21-jre; container smoke test WITH the compose-style mounted conf: Application started (Prod), HTTP 200, CSP/X-Frame headers present, CSRF round-trip 200/403; in-app browser check of /, /data, /learning, /profile: zero console errors, zero failed requests, jQuery 3.7.1 active, UI renders correctly.
REMAINING (documented follow-ups, deliberately deferred):
[ ] Bootstrap 5.3 migration: the dashboard templates and ALL jQuery plugins (bootstrap-treeview, bootstrap-switch, bootstrap-toggle, dynatable, jsonform, fileupload) are Bootstrap-3-era; a BS5 rewrite is a separate front-end workstream, not a dependency bump.
[ ] CSP nonces: drop 'unsafe-inline' from script-src by enabling play.filters.csp.nonce after refactoring the 21 inline onclick handlers in data/profile/learning templates into external JS (nonce does not cover inline event handlers).
[ ] SRI for any future CDN-hosted assets (current assets are same-origin; Google Fonts link is the only external resource).
[ ] Tighten play.filters.csp frame-src (currently http: https: for the deployment-specific Kibana iframe).
Phase 3 — learning and commons — DONE (2026-12-06)
[x] Regression suite kept: 95 Java tests on JUnit 5 (Phase 1) + 5 new ES integration tests = 100; same 8 pre-existing failures, 0 errors, before/after identical.
[x] Colt FULLY REMOVED, replaced by commons-math3 (already a dependency):
    DoubleArrayList → ResizableDoubleArray (addElement/getElement/getNumElements/getElements)
    DoubleMatrix2D/DenseDoubleMatrix2D → RealMatrix/Array2DRowRealMatrix (getEntry/setEntry/getRowDimension/getColumnDimension)
    DoubleMatrix1D/viewRow/viewColumn → RealVector/getRowVector/getColumnVector
    cern.jet.stat.Descriptive → StatUtils + explicit sample-variance formula (matches Colt numerics; verified by unchanged test results) + PearsonsCorrelation
    cern.jet.random.Uniform/RandomSeedGenerator → RandomDataGenerator.nextUniform (RNG fields made transient: not configuration state)
    Test-support class FNSS2015 migrated too. Zero regressions.
[x] ELKI decision: KEEP 0.7.5. Rationale: 0.8.x is not published to Maven Central; the ELKI algorithms (DBSCANClusterer, OneClassSVM) remain reachable through the reflection-based algorithm registry (Algorithms.Class.forName), so removing them would delete advertised functionality. Weka kept (3.9.7, actively used by DecisionTree/NaiveBayes).
[x] Elasticsearch decoupled from commons via new LogSource interface (com.rocaweb.commons.recording):
    ElasticLogSource — low-level REST client (org.elasticsearch.client:elasticsearch-rest-client 8.19.26) on port 9200. Chosen over elasticsearch-java because the typed client sends vendor media types that ES 5.6 (still bundled in Docker until Phase 5) rejects; the low-level client speaks plain JSON and works against ES 5.6–9.x.
    FileLogSource — offline PDML captures through the same contract (delegates to PDMLReader).
    ElasticSearchConnector (TransportClient) deleted; org.elasticsearch:elasticsearch + transport deps and netty-all/netty-bom removed.
[x] Mapping types removed (ES 7+ has none): searches no longer set types; elastic.index.type / elastic.cluster config keys removed; elastic.port 9300 → 9200 in webui and docker confs.
[x] Legacy VFS bugs fixed (found by the new integration tests):
    FSManager.resolveFile() mangles file:/// URLs into bogus relative paths (new File(url)); createFile() and resolveFromBase() now use URL-aware resolve(). Clustering previously wrote into a bogus "file:/..." directory under the CWD.
    ElasticLogSource no longer closes the caller's root filesystem per hit (LogSource contract: caller owns lifecycle).
    webui ESModel/PDMLCrudModel resolve their file:/// URLs with resolve().
[x] ElasticLogSourceTest: 5 integration tests, skipped via JUnit assumptions when no ES is reachable; VERIFIED against a live Elasticsearch 5.6.3 container with a seeded logstash_mod_security-test index (list, pattern, parse, scroll all pass).
Verification (2026-12-06): mvn clean install with live ES: 100 tests / 8 pre-existing failures / 0 errors; webui sbt test 22/22; webui Docker smoke test with mounted conf (see Phase 2 procedure).
Phase 4 — validation (Lua) and agent — 4a DONE (2026-12-06); 4b engine migration deferred by decision
DECISION (user, 2026-12-06): incremental path — harden the distro ModSecurity 2.9 now; migrate to Coraza/ModSecurity v3 later (Phase 4b), because v3/Coraza dropped Lua and migration requires porting the 4 validators AND the rule generator.
Findings that shaped 4a:
- Torch7/OSBF-Lua ("moonfilter") was referenced by NO configuration: dead weight, removed.
- rocaweb.conf was never loaded by any vhost/include: the demo contract rules were inert.
- Demo ARGS rules used phase:1 (ARGS only exist in phase:2); the Java generator already emits phase:2 correctly.
- Two chains lacked TX.threshold / TX.name, which would nil-error the Lua validators.
- mods-enabled/security2.load LoadFile'd Torch's libluajit.so (image unbuildable without Torch).
- vhosts had ProxyRequests On (open forward proxy) and CRS 2.x include paths.
- CRS crs-setup.conf sets a pass-based SecDefaultAction; contract rules must declare their own default after the CRS includes.
[x] Removed docker/agent/lua/moonfilter and osbf-lua-2.0.4; Dockerfile no longer builds Torch7/OSBF; LuaJIT LoadFile removed (distro liblua; ModSecurity 2.9.5 here is Lua 5.1).
[x] Lua portability: math.pow (removed in Lua 5.3+) → ^ operator in attributelength.lua / attributecharacterdistribution.lua (works on 5.1–5.4).
[x] rocaweb.conf moved to docker/agent/rules/ (loaded via the existing /opt/rocaweb/rules/*.conf include); commented /home/damadouk junk removed; phase:1→phase:2; missing TX vars added; SecDefaultAction deny,status:406 declared after CRS includes.
[x] Agent image: ubuntu:22.04 pinned; apache2 + libapache2-mod-security2 + modsecurity-crs (CRS 3.x) + curl; runs as www-data via setpriv in entrypoint.sh; HEALTHCHECK /healthz; EXPOSE 8080; SEC_RULE_ENGINE env (On/Off/DetectionOnly, validated, default DetectionOnly) applied by entrypoint.
[x] Vhosts: ProxyRequests Off; CRS 3.x paths (/etc/modsecurity/crs/...); /healthz rewrite probe; Listen 8080 (non-root); envvars PID file moved into the chowned run dir.
[x] Compose: agents use the entrypoint (command removed), SEC_RULE_ENGINE passthrough, 80:8080 publishing, stray 3306 exposure removed, modsecurity bind-mount removed (baked into image so the entrypoint can edit it safely).
VERIFIED live (docker build + reverse proxy in front of a backend):
- On mode: contract violation (ps outside learned character language) → 406; unrelated request → 200; /healthz → 200.
- DetectionOnly mode: abnormal-length ps → 200 AND audit log records rule id:51 with the Chebychev value (detection without blocking).
- Apache master+workers run as www-data; CRS 3.3 loaded alongside contract rules.
[ ] Phase 4b (deferred): Coraza (Go) + OWASP CRS 4 or ModSecurity v3; port the 4 Lua validators (70–213 lines each, thin m.getvar/m.getvars/m.log API) to Go custom operators or a scoring sidecar; update ModSecurityFormat.java (SecRuleScript → operator syntax); then retire ModSecurity 2.9 (EOL upstream).
Note: the demo learned profile was historically internally inconsistent (character-class regex minimum length 28 vs length model mean 7.87). RESOLVED (2026-12-06): the profile is regenerated from a documented corpus (docker/agent-coraza/training/, parameters email/password/q) by DemoProfileGenerator via `make demo-rules`; every contract is verified to accept its own training values, regexes are anchored like ModSecurityFormat's, and the ICD rule is emitted only with full training coverage (skipped for high-entropy passwords). Live smoke: normal traffic logs nothing; over-long/padded/SQLi values fire the expected contracts.

Phase 5 — ELK/OpenSearch, Compose, CI — DONE (2026-12-06)
[x] Licensing decision: ELK replaced by OpenSearch 2.19.8 + OpenSearch Dashboards 2.19.7 (Apache-2.0), keeping the GPLv3 project license-clean. Logstash 7.10.2-oss (last Apache-2.0 Logstash) + logstash-output-opensearch plugin.
[x] Logstash pipeline rewritten: the legacy conf.d file contained the whole pipeline TWICE (double inputs/filters) and a geoip filter that cannot work on 7.10 (licensed DB); now a single clean pass (section splitter ruby, A/B/F/H/K parsing, stopwatch date) writing to OpenSearch. Bundled-plugin installs removed; custom-patterns gem-dir hack removed (unused); index template modernized (index_patterns, keyword/text, no _default_/_all/types).
[x] docker/elasticsearch and docker/kibana removed; docker/opensearch + docker/opensearch-dashboards configs added (single-node, security plugin disabled for the demo, documented).
[x] Compose rewritten: no version key; links → depends_on with service_healthy conditions; healthchecks on every service; profiles elk / webgoat for optional services; named volume for OpenSearch; project-local networks; logstash setfacl stale-filename command removed (reads modsec_alert.log).
[x] Backends modernized: Hackazon (PHP5-era, committed zip) replaced by OWASP Juice Shop v20.5.0 (pinned image); WebGoat 7.1 (2018) → webgoat/webgoat:v2026.5; agent vhost proxies to juiceshop:3000; docker/hackazon removed.
[x] WebUI image: multi-stage Dockerfile (maven:3.9-temurin-21 → sbtscala/scala-sbt temurin-21/sbt-1.13/Scala-3.3.9 → temurin:21-jre), build context = repo root; committed-tarball workflow and docker/webui/build.sh retired; root .dockerignore added.
[x] CI: .github/workflows/ci.yml (Maven build + regression suite with surefire artifacts, webui sbt test, Docker image builds, manual OWASP dependency-check job); pom ciManagement Travis → GitHub Actions. Dependabot config from Phase 1.
[x] Developer tooling: Makefile (up/up-elk/up-all/down/test/test-webui/build/logs/clean), .editorconfig, .dockerignore; README stack description updated (OpenSearch URLs, profiles, Juice Shop).
VERIFIED live (full compose stack, 2026-12-06):
- Default profile: juiceshop + agent-juiceshop + webui all healthy; agent proxies Juice Shop (200), /healthz 200, webui 200.
- elk profile: opensearch + opensearch-dashboards + logstash healthy; abnormal request through the agent (DetectionOnly) → ModSecurity audit log → Logstash → OpenSearch index logstash_mod_security_alert-2026.12.06 (1 live doc; historical 2018 audit logs in docker/var also ingested).
- webui /data/input/es lists the OpenSearch indices via the Phase 3 low-level REST client (proves ES-5.6→OpenSearch-2.x compatibility of the client).
- Fixes found during verification: Juice Shop image is distroless (healthcheck must use exec form with /nodejs/bin/node, no shell); compose-relative validation mount was ../../validation (outside the repo) → ../validation; OpenSearch needed mem_limit 2g + capped Dashboards/Logstash heaps on memory-constrained hosts.
Suggested order and effort
Phase	Scope	Rough effort	Risk	Status
0	Log4j, secrets, build mismatch, binaries, image pins	1–3 days	Low	DONE
1	Java 21, Maven/deps, JUnit 5	1–2 weeks	Medium	DONE
2	Play 3/Scala 3, front-end, tests	3–5 weeks	High	CORE DONE (BS5/CSP-nonces follow-ups open)
3	ES REST client, ML deps, decoupling	1–2 weeks	Medium	DONE
4	Agent/WAF/ML runtime	3–5 weeks	High	4a DONE (4b engine migration deferred)
5	ELK/OpenSearch, Compose, CI	1–2 weeks	Medium	DONE
Biggest risks: Play 3/Scala 3 migration (consider Play 2.9/Scala 2.13 as a stepping stone), ELKI API changes, ES TransportClient removal, and Torch7/OSBF replacement. The existing 95 Java tests plus the learning/src/test/resources corpora give you a decent regression baseline for the algorithm changes.
Test baseline measured during Phase 0 (2026-12-06, JDK 8): commons 2/2 pass; learning 93 tests with 8 PRE-EXISTING failures (ContigousSubstringRewardTest x3, CrossValidationTest x2, AlignmentAParametersTest, CrossValidationParamTest, JobTest) — identical on unmodified HEAD; ElasticSearchConnectorTest (5 tests) needs a live ES node on 9300. Fixing these 8 failures belongs to Phase 3.

First pull requests I’d open
[x] Bump Log4j to 2.24.3. (Phase 0)
[x] Remove sun.misc.IOUtils. (Phase 0)
[x] Delete committed tarball/zip; Hackazon fetched with checksum, webui tarball built by docker/webui/build.sh. (Phase 0)
[x] Fix webui build: webui/pom.xml deleted, sbt is the single build. (Phase 0)
[x] Replace ES TransportClient with the REST client and change the port from 9300 to 9200. (Phase 3)
[x] Fix the agent Dockerfile (sudo \ , Python 2 packages) and pin base images. (Phase 0)
[x] Add .dockerignore (docker/webui) and scripts/up.sh; compose network is project-local. (Phase 0)
[x] Add a GitHub Actions workflow. (Phase 5)
