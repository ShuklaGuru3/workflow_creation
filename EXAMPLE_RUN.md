# Example run-through

This walkthrough uses the **Recruitment** workflow on **port 8081**.

Flow:

```text
t_details → t_screen ──(yearsOfExp < 2)──► t_reject   (COMPLETED)
                │
                └─(else)──► t_interview → t_hired     (COMPLETED)
```

Prerequisite: start the service first.

```bash
cd machine-coding
./mvnw spring-boot:run
```

---

## 1. Create the workflow definition

```bash
curl -s -X POST http://localhost:8081/api/v1/workflows \
  -H 'Content-Type: application/json' \
  -d '{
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
}'
```

Copy `data.id` from the response. That is your **workflow id** (`WF_ID`).

Optional: fetch it back.

```bash
curl -s http://localhost:8081/api/v1/workflows/WF_ID
```

---

## 2. Path A — junior candidate → rejected

### 2a. Start a run

```bash
curl -s -X POST http://localhost:8081/api/v1/workflows/WF_ID/runs
```

Copy `data.id` — that is your **run id** (`RUN_A`).  
Expect `status: RUNNING` and active task `t_details`.

### 2b. Check status anytime

```bash
curl -s http://localhost:8081/api/v1/runs/RUN_A
```

### 2c. Submit candidate details (`yearsOfExp: 1`)

```bash
curl -s -X POST http://localhost:8081/api/v1/runs/RUN_A/submit \
  -H 'Content-Type: application/json' \
  -d '{
    "mode": "FINISH",
    "data": {
      "fullName": "Riya Shah",
      "yearsOfExp": 1
    }
  }'
```

### Expected result (Path A)

| Check | Value |
|-------|--------|
| `status` | `COMPLETED` |
| Path | `t_details` → `t_screen` → `t_reject` |
| Interview | skipped |

Branching rule `yearsOfExp < 2` matches, so the engine goes to the reject terminal with no further human input.

---

## 3. Path B — senior candidate → interview → hired

Use the **same** `WF_ID` (same definition), new run.

### 3a. Start another run

```bash
curl -s -X POST http://localhost:8081/api/v1/workflows/WF_ID/runs
```

Copy `data.id` → `RUN_B`.

### 3b. Submit candidate details (`yearsOfExp: 5`)

```bash
curl -s -X POST http://localhost:8081/api/v1/runs/RUN_B/submit \
  -H 'Content-Type: application/json' \
  -d '{
    "mode": "FINISH",
    "data": {
      "fullName": "Aman Verma",
      "yearsOfExp": 5
    }
  }'
```

### Expected mid-state

| Check | Value |
|-------|--------|
| `status` | `RUNNING` |
| Active task | `t_interview` |
| Completed so far | `t_details`, `t_screen` |

`yearsOfExp < 2` is false → fallback → interview.

### 3c. Submit interview feedback

```bash
curl -s -X POST http://localhost:8081/api/v1/runs/RUN_B/submit \
  -H 'Content-Type: application/json' \
  -d '{
    "mode": "FINISH",
    "data": {
      "interviewPassed": true
    }
  }'
```

### Expected result (Path B)

| Check | Value |
|-------|--------|
| `status` | `COMPLETED` |
| Path | `t_details` → `t_screen` → `t_interview` → `t_hired` |
| `collectedData` | includes `fullName`, `yearsOfExp`, `interviewPassed` |

---

## 4. Optional: save progress without finishing a step

```bash
curl -s -X POST http://localhost:8081/api/v1/runs/RUN_ID/submit \
  -H 'Content-Type: application/json' \
  -d '{
    "mode": "SAVE",
    "data": { "fullName": "Draft name only" }
  }'
```

Does not advance the step or the workflow.

---

## 5. Optional: cancel a run still in progress

```bash
curl -s -X POST http://localhost:8081/api/v1/runs/RUN_ID/cancel
```

Only works while `status` is `RUNNING`.

---

## Quick reference

| Concept | Where you get it |
|---------|------------------|
| `WF_ID` | `data.id` from `POST /api/v1/workflows` |
| `RUN_ID` | `data.id` from `POST /api/v1/workflows/{WF_ID}/runs` |
| Current task | `data.activeTasks` on `GET /api/v1/runs/{RUN_ID}` |
| Overall status | `data.status` → `RUNNING` / `COMPLETED` / `CANCELLED` |
