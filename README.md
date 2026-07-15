# Configurable Workflow Engine

A Spring Boot service that lets you **define a workflow once** and **run it many times** through a REST API.

Each workflow is a graph of tasks:

| Task type | Who resolves it | Purpose |
|-----------|-----------------|---------|
| `DATA_ENTRY` | Human | Collect configurable inputs (text, number, boolean, selects), optionally across multiple steps |
| `BRANCHING` | Engine | Pick the next task using a spell expression like `yearsOfExp < 2` |
| `TERMINAL` | Engine | End the run |

When a run starts, the definition is **snapshotted**. Later edits to the template do not affect that run.

## Quick start

```bash
cd machine-coding
./mvnw spring-boot:run
```

Service listens on **http://localhost:8081**

```bash
curl http://localhost:8081/api/v1/health
```

## Docs

| File | Contents |
|------|----------|
| [EXAMPLE_RUN.md](./EXAMPLE_RUN.md) | Full curl walkthrough — create workflow, start runs, drive both branch paths to completion |
| [machine-coding/README.md](./machine-coding/README.md) | API contract, branching expression rules, project layout |

## API overview

| Method | Path | Purpose |
|--------|------|---------|
| `POST` | `/api/v1/workflows` | Create a workflow definition |
| `GET` | `/api/v1/workflows/{id}` | Fetch a definition |
| `POST` | `/api/v1/workflows/{id}/runs` | Start a run (returns `runId`) |
| `GET` | `/api/v1/runs/{runId}` | Inspect status, active/completed tasks, collected data |
| `POST` | `/api/v1/runs/{runId}/submit` | `SAVE` or `FINISH` the current data-entry step |
| `POST` | `/api/v1/runs/{runId}/cancel` | Cancel a running run |

## Example flow (recruitment)

```text
t_details (DATA_ENTRY)
    → t_screen (BRANCHING: yearsOfExp < 2 ?)
        → yes → t_reject (TERMINAL)
        → no  → t_interview (DATA_ENTRY: interviewPassed true/false)
                    → t_hired (TERMINAL)
```

Same definition + different inputs → different paths; both complete.

See **[EXAMPLE_RUN.md](./EXAMPLE_RUN.md)** for copy-paste curls.

## Stack

- Java 17
- Spring Boot 4
- In-memory datastore (no DB required)
