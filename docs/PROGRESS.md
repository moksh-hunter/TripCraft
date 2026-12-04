# Project progress

## Phase 0 · Foundation and planning

**Review date:** 2026-12-04. **Branch:** `chore/project-foundation`. **Baseline:** `a57597d` on `main`. The authorized deliverable is a repository foundation for review. Application implementation starts after Phase 1 approval.

### Completed

- Defined the MVP through Phase 7 and the acceptance gates for Phases 0–12.
- Designed the feature boundaries, MVC request flow, normalized relational model, owner checks and money calculations. See [decisions](DECISIONS.md) for the selected alternatives.
- Established coding, security, testing and Git conventions, the isolated MySQL strategy, deployment planning and phase-specific teaching notes.
- Integrated independent, read-only architecture, database and security/QA reviews. The lead coordinated all repository edits on the feature branch.

### Verification record

| Check | Phase 0 observation |
| --- | --- |
| Initial Git inspection | Clean main branch, tracking origin/main. The initial commit tracks README, MIT license and .gitignore. The configured fetch and push remote targets moksh-hunter/TripCraft on GitHub. |
| Remote reachability | Git HTTPS ref lookup confirmed the main baseline. Restricted network access required an approved Git invocation. |
| Java and Maven | Default shell Java and Maven runtime reported 17.0.20.1. Process-scoped JAVA_HOME selected Temurin Java and javac 21.0.13.1 and Maven 3.9.11 on that JDK. Git reported 2.52.0.windows.1. |
| Storage | Confirmed designated JDK, Maven installation, D: Maven repository, MySQL installation, my.ini and data directory exist. Local VS Code settings reference the D: repository. Shell Maven options and active settings files did not select it. Pass the cache explicitly for builds. |
| MySQL | Client and server binaries reported 8.4.13 via version flags. No database connection, query, migration or service change was needed. |
| Repository checks | Verified 12 Markdown documents, 25 relative links, three Mermaid block types and all 13 roadmap rows. Ten sensitive/local/generated path samples were ignored and six intended source/wrapper samples were trackable. The MIT license blob matched the baseline. |
| Application build and tests | No POM, wrapper or application sources in Phase 0. No application build or tests ran. Dependency downloads and database connectivity remain untested. |

### Known issues, pending tasks and next gate

The shell defaults to JDK 17 and the explicit dependency-cache selection matters outside VS Code. Follow the [build preflight](TESTING.md) in Phase 1. The supplied cache had no top-level package directories during inspection. Plan for the first dependency download on D:.

Next task, pending approval, is **Phase 1 · Spring Boot skeleton and foundational MVC**. Verify the selected stable Boot dependency set, pin the wrapper, render the landing page and run the first context and MVC tests. Database initialization belongs to Phase 2.
