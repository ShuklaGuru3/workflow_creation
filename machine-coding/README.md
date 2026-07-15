# Configurable Workflow Engine

Spring Boot service that lets you author a reusable workflow definition (graph of tasks), start runs from it, and drive each run to completion through a REST API.

Runs execute against a **snapshot** of the definition taken at start time, so later edits to the definition do not affect in-flight or past runs.

## Stack

- Java 17
- Spring Boot 4
- In-memory stores (no external DB)

## Run

```bash
./mvnw spring-boot:run
```

Health check:

```bash
curl http://localhost:8081/api/v1/health
```

## Task kinds

| Type | Who completes it | Behaviour |
|------|------------------|-----------|
| `DATA_ENTRY` | Human | Collects configurable fields over one or more ordered steps. Supports `SAVE` (draft) and `FINISH` (complete current step). Finishing the last step completes the task and follows `nextTaskId`. |
| `BRANCHING` | Engine | Evaluates spell expressions against `collectedData`. First matching rule wins; otherwise `fallbackNextTaskId`. |
| `TERMINAL` | Engine | Ends the run (`COMPLETED`). |

## Branching spell expressions

Rules use plain expressions (not a structured AST):

```text
yearsOfExp > 2
yearsOfExp < 2
interviewPassed == true
preferredRole == "Backend"
```

Supported operators: `>`, `<`, `>=`, `<=`, `==`, `!=`.

Left side must be a field `key` collected earlier on the run. Right side may be a number, boolean (`true`/`false`), or quoted string.

If the referenced field is **missing** from `collectedData`, that rule does not match (engine tries the next rule, then fallback). This keeps field schemas fully workflow-configurable — the engine never hardcodes field names.

## API contract

All responses wrap payload as:

```json
{ "success": true, "message": "OK", "data": { ... } }
```

### Create workflow definition

`POST /api/v1/workflows`

```bash
curl -s -X POST http://localhost:8081/api/v1/workflows \
  -H 'Content-Type: application/json' \
  -d @- <<'EOF'
{
  "name": "Recruitment",
  "entryTaskId": "t_details",
  "tasks": {
    "t_details": {
      "id": "t_details",
      "name": "Candidate details",
      "type": "DATA_ENTRY",
      "steps": [
        {
          "id": "step1",
          "fields": [
            { "key": "fullName", "label": "Full name", "type": "TEXT", "required": true },
            { "key": "yearsOfExp", "label": "Years of experience", "type": "NUMBER", "required": true }
          ]
        }
      ],
      "nextTaskId": "t_screen"
    },
    "t_screen": {
      "id": "t_screen",
      "name": "Screen by experience",
      "type": "BRANCHING",
      "rules": [
        { "expression": "yearsOfExp < 2", "nextTaskId": "t_reject" }
      ],
      "fallbackNextTaskId": "t_interview"
    },
    "t_interview": {
      "id": "t_interview",
      "name": "Interview feedback",
      "type": "DATA_ENTRY",
      "steps": [
        {
          "id": "step1",
          "fields": [
            { "key": "interviewPassed", "label": "Interview passed", "type": "BOOLEAN", "required": true }
          ]
        }
      ],
      "nextTaskId": "t_hired"
    },
    "t_reject": {
      "id": "t_reject",
      "name": "Rejected - low experience",
      "type": "TERMINAL"
    },
    "t_hired": {
      "id": "t_hired",
      "name": "Process complete",
      "type": "TERMINAL"
    }
  }
}
EOF
```

### Fetch definition

`GET /api/v1/workflows/{id}`

### Start a run

`POST /api/v1/workflows/{id}/runs`

Copies the definition into `definitionSnapshot` on the run, activates `entryTaskId`, then auto-advances through any leading BRANCHING/TERMINAL tasks until a DATA_ENTRY task waits (or the run completes).

### Inspect a run

`GET /api/v1/runs/{runId}`

Returns overall `status`, `collectedData`, `completedTasks`, and `activeTasks`.

### Submit to the active data-entry task

`POST /api/v1/runs/{runId}/submit`

```json
{
  "mode": "SAVE" | "FINISH",
  "data": { "yearsOfExp": 1, "fullName": "Riya" }
}
```

- `SAVE` — stores draft values for the current step; does not advance.
- `FINISH` — validates required fields, completes the current step; on the last step, merges outputs into `collectedData`, completes the task, and auto-advances through branching/terminal tasks.

### Cancel a run

`POST /api/v1/runs/{runId}/cancel`

Only allowed while `status` is `RUNNING`.

## Worked example: both sides of the branch

Graph:

```text
t_details → t_screen ──(yearsOfExp < 2)──► t_reject (TERMINAL)
                │
                └─(fallback)──► t_interview → t_hired (TERMINAL)
```

### Path A — junior (`yearsOfExp: 1`) → reject

```bash
# 1) create definition (save returned data.id as WF_ID)
# 2) start run
curl -s -X POST http://localhost:8081/api/v1/workflows/$WF_ID/runs
# → RUN_A

# 3) finish candidate details
curl -s -X POST http://localhost:8081/api/v1/runs/$RUN_A/submit \
  -H 'Content-Type: application/json' \
  -d '{"mode":"FINISH","data":{"fullName":"Riya Shah","yearsOfExp":1}}'
```

Expected: engine evaluates `yearsOfExp < 2` → true → `t_reject` → `status: COMPLETED`. No interview step.

### Path B — senior (`yearsOfExp: 5`) → interview → hired

```bash
curl -s -X POST http://localhost:8081/api/v1/workflows/$WF_ID/runs
# → RUN_B

curl -s -X POST http://localhost:8081/api/v1/runs/$RUN_B/submit \
  -H 'Content-Type: application/json' \
  -d '{"mode":"FINISH","data":{"fullName":"Aman Verma","yearsOfExp":5}}'
# → active task is t_interview

curl -s -X POST http://localhost:8081/api/v1/runs/$RUN_B/submit \
  -H 'Content-Type: application/json' \
  -d '{"mode":"FINISH","data":{"interviewPassed":true}}'
```

Expected: branch falls through to interview, then `t_hired` → `status: COMPLETED`.

Same definition, different inputs, different paths — both reach completion.

## Immutability of runs vs definitions

On `POST .../runs`, the service deep-copies the definition into `run.definitionSnapshot`. All progression (next edges, field schemas, branch expressions) reads only from that snapshot.

## Project layout

```text
controller/     WorkflowController, RunController, HealthController
service/        WorkflowService
service/engine/ WorkflowEngine, ExpressionEvaluator
repository/     WorkflowDefinitionRepository, WorkflowRunRepository
model/workflow/ domain types
dto/            request bodies
```
