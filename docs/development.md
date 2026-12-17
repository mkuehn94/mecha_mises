# Development

## Requirements

- Java 25. Newer versions run the tests, but the code formatter fails on Java 27, so `mvn verify` needs 25.
- Maven 3.9.9 or newer
- Docker, to build and run the container image

## Commands

After cloning, run `ci/check-local-files --setup` to install local exclusions in `.git/info/exclude`.
The same script checks the Git index in CI before builds.


| What                                   | Command                              |
|----------------------------------------|--------------------------------------|
| Run the tests                          | `mvn test`                        |
| Format the code                        | `mvn spotless:apply`              |
| Check code, run tests and build the jar      | `mvn verify`                      |
| Start the application                  | `mvn spring-boot:run`             |
| Build the container image              | `mvn verify && docker build -t mecha-mises .` |

Before integration, run `mvn clean verify` followed by `mvn org.pitest:pitest-maven:mutationCoverage` and the container build.
CI and release also run offline recovery and monitoring checks and exercise the packaged UI
[with and without JavaScript](../ci/browser/README.md). PIT mutates domain and application classes, using only tests in those layers.
See `target/pit-reports/` for surviving mutations.

The build runs application unit tests separately and measures only that run. Place each such test below
`src/test/java/zone/ancap/mechamises/application/` and name it `*Test.java`. Minimum coverage is 95% of lines and
90% of branches across the application layer. Read the report at `target/site/jacoco/index.html`.
PMD limits cognitive complexity to ten points per method or constructor in production code.

Once started, the application reports its health at `http://localhost:8080/mecha_mises/actuator/health`.

## Releasing

Tag the verified master commit and push only that tag, and GitHub runs all checks, publishes the image to `ghcr.io` and deploys it:

```
git tag v0.1.0
git push origin v0.1.0
```

If the new version fails its health check, rollback requires an emergency stop on the previous database.
Follow the [recovery procedure](operations/recovery.md) before resuming activity.
A new server is prepared once with `deploy/setup-server.sh`. The private half of the key given to it belongs in the
secret `DEPLOY_SSH_KEY` of the GitHub environment `production`, which should require the approval of the owner. After a change to `deploy/deploy-mecha-mises`, run the setup again.

## Architecture

The code follows Domain-Driven Design with a hexagonal (ports and adapters) layout. The only class directly
under `zone.ancap.mechamises` is the Spring Boot entry point. The three top-level packages are layers.
Within a layer the next package identifies one of these bounded contexts.

| Context     | Responsibility                                                                        |
|-------------|---------------------------------------------------------------------------------------|
| `answering` | The core: from a mention to a decision, a draft, review and the posted reply  |
| `knowledge` | Looks up what the literature says; the wiki and how it is reached are adapter details |
| `inference` | Asks a language model to produce text and reports the cost                            |
| `xaccount`  | The bot's account on X: signing in and keeping the sign-in alive                        |
| `policy`    | Limits, budgets, the system prompt and the rules the operator sets                    |
| `audit`     | The books on what every call to an outside service cost                               |
| `admin`     | The operator's web interface                                                          |

The layers have distinct responsibilities.

- `domain`: the model and its rules, in plain Java without any framework
- `application`: the use cases, which reach the outside world only through ports
- `infrastructure` contains inbound and outbound adapters and Spring configuration

The build enforces the package layout and these dependency rules.

1. The domain depends only on the JDK and on itself.
2. The domain of one context is never built on the domain of another.
3. Application code depends only on the JDK, application contracts and domain types.
4. Contexts never depend on each other in a circle.

The rules live in `src/test/java/zone/ancap/architecture`. `HexagonalArchitectureTest` proves
that each rule catches the mistake it exists for; `ArchitectureTest` applies the rules to the real code.
