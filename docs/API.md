# API Reference

[Back to README](../README.md)

Interactive OpenAPI / Swagger documentation is served at `http://localhost:8080/swagger-ui.html` (raw OpenAPI JSON at `/v3/api-docs`).

All monetary values are in **integer minor units (pence)** (`100` = £1.00). Machine IDs must match `^[a-zA-Z0-9_-]{1,64}$`.

---

## Endpoints

### 1. List Machines — `GET /api/v1/machines`
Returns all configured machines sorted by `id`.

```bash
curl -s http://localhost:8080/api/v1/machines
```

---

### 2. Read Machine State — `GET /api/v1/machines/{id}`
Returns the machine's current float, free plays available, configuration, and whether a Full House is mathematically possible (`colours.size() >= slotCount`).

```bash
curl -s http://localhost:8080/api/v1/machines/default
```

```json
{
  "id": "default",
  "slotCount": 4,
  "colours": ["black", "white", "green", "yellow"],
  "smallPrizeAdjacentCount": 2,
  "playCostPence": 100,
  "floatPence": 10000,
  "freePlaysAvailable": 0,
  "fullHousePossible": true
}
```

---

### 3. Configure Machine — `PUT /api/v1/machines/{id}`
Creates a new machine or reconfigures an existing one (resetting `floatPence` to `startingFloatPence` and `freePlaysAvailable` to `0`). `smallPrizeAdjacentCount` (`k`) is optional and defaults to `2`.

```bash
curl -s -X PUT http://localhost:8080/api/v1/machines/custom-1 \
  -H "Content-Type: application/json" \
  -d '{
    "slotCount": 6,
    "colours": ["black", "white", "green", "yellow", "red", "blue"],
    "smallPrizeAdjacentCount": 3,
    "playCostPence": 200,
    "startingFloatPence": 5000
  }'
```

**Validation bounds:**
- `slotCount`: `2` .. `100,000`
- `colours`: `2` .. `10,000` unique, non-blank entries (max `64` chars each; normalised lowercase, duplicates rejected)
- `smallPrizeAdjacentCount` (`k`): `2` .. `slotCount` (defaults to `2`)
- `playCostPence`: `>= 1` (capped against `5x` overflow)
- `startingFloatPence`: `>= 0`

---

### 4. Play Machine — `POST /api/v1/machines/{id}/play`
Spins the machine, evaluates prizes, updates `floatPence` and `freePlaysAvailable` atomically under a row lock, and returns the outcome.

**Optional query parameter:** `?includeSlots=true|false`
- When omitted: returns `slots` inline if `slotCount <= 1,000`, and automatically omits `slots` (`slotsIncluded: false`, `slots: null`, while always returning `slotCount`) above `1,000` slots to prevent multi-MB JSON payloads.
- Pass `?includeSlots=true` or `?includeSlots=false` to override explicitly.

```bash
curl -s -X POST http://localhost:8080/api/v1/machines/default/play
```

```json
{
  "machineId": "default",
  "slotCount": 4,
  "slotsIncluded": true,
  "slots": ["white", "white", "yellow", "green"],
  "prizeType": "SMALL_PRIZE",
  "payoutPence": 500,
  "shortfallPence": 0,
  "freePlaysCredited": 0,
  "freePlayUsed": false,
  "remainingFloatPence": 9600,
  "freePlaysRemaining": 0
}
```

---

## Error Responses (RFC 7807 `application/problem+json`)

Errors never expose stack traces or internal parser/framework class names:

| Status | Cause | Example Response |
|---|---|---|
| `400 Bad Request` | Bean validation, domain invariant (e.g. duplicate colours), invalid ID, or malformed JSON | `{"title":"Invalid Request","status":400,"detail":"colours must not contain duplicates: red"}` |
| `404 Not Found` | Unknown machine ID or unexposed path | `{"title":"Machine Not Found","status":404,"detail":"Fruit machine not found: unknown"}` |
| `409 Conflict` | Concurrent DB conflict or numeric balance overflow | `{"title":"Conflict","status":409,"detail":"Concurrent update conflict; please retry"}` |
| `500 Internal Server Error` | Unexpected server error (logged server-side only) | `{"title":"Internal Server Error","status":500,"detail":"An unexpected error occurred"}` |

---

## Observability & Actuator Endpoints

Only `/actuator/health` and `/actuator/metrics` are exposed (sensitive endpoints such as `/actuator/env` and `/actuator/beans` return `404`):

- `GET /actuator/health` — liveness & readiness health status
- `GET /actuator/metrics/fruitmachine.plays.total` — total spins (tagged by `prizeType` and `freePlayUsed`)
- `GET /actuator/metrics/fruitmachine.payout.pence.total` — cumulative payouts in pence
- `GET /actuator/metrics/fruitmachine.freeplays.credited.total` — cumulative shortfall free plays credited
