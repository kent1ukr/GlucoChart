# LibreLinkUp API description

LibreLinkUp is Abbott's app for following someone else's FreeStyle Libre glucose data. Its HTTP API
is **not officially documented**. Everything here comes from community reverse-engineering (see
[Sources](#sources)) and from what this project observed in real responses. Fields and behaviour can
change without notice, so the app treats every response field as optional.

Placeholders in this file: `{patientId}`, `{connectionId}`, `{region}`, `<token>`. No real ids,
tokens or personal data are included.

## Contents

- [Basics](#basics)
  - [Servers](#servers)
  - [Request headers](#request-headers)
  - [Authentication](#authentication)
  - [Response envelope](#response-envelope)
  - [Glucose measurement object](#glucose-measurement-object)
- [Supported APIs (used by GlucoChart)](#supported-apis-used-by-glucochart)
  - [POST /llu/auth/login](#post-lluauthlogin)
  - [GET /llu/connections](#get-lluconnections)
  - [GET /llu/connections/{patientId}/graph](#get-lluconnectionspatientidgraph)
  - [GET /llu/connections/{patientId}/logbook](#get-lluconnectionspatientidlogbook)
- [Unsupported APIs](#unsupported-apis)
- [Sources](#sources)

---

## Basics

### Servers

| Server | URL | Notes |
|---|---|---|
| Global | `https://api.libreview.io` | Used by GlucoChart (`BuildConfig.BASE_URL`). |
| Regional | `https://api-{region}.libreview.io` | `{region}` is one of `ae`, `ap`, `au`, `ca`, `de`, `eu`, `eu2`, `fr`, `jp`, `la`, `us` (from the country config's `regionalMap`). `https://api-eu.libreview.io` is kept as `BuildConfig.BASE_URL_EU`. |

- Login on the global server may answer with a **region redirect** instead of a token (see
  [login](#post-lluauthlogin)). The client must then repeat the login on the regional server.
  GlucoChart follows the redirect once: it signs in on the regional server, remembers the region
  with the session and sends all later requests there. A second redirect is treated as a failed
  login.
- The country config lists the EU server for NL accounts, but in practice an NL account worked on
  the global server too (observed 2026-12-07).

### Request headers

| Header | Value | Required |
|---|---|---|
| `product` | `llu.android` | Yes |
| `version` | App version, e.g. `4.16.0` | Yes. Older versions may be refused; the country config reports `MinVersion` (`4.16.0` as of 2026-12-07). Community sources show older values (`4.2.1`, `4.7`). |
| `Content-Type` / `Accept` | `application/json` | Yes |
| `Authorization` | `Bearer <token>` | Every call except login |
| `Account-Id` | SHA-256 hex digest of the user id (`data.user.id` from login) | Required by newer API versions next to the token. Sending the raw user id fails with `AccountIdMismatch`. |

GlucoChart sets these in `GlobalHeadersInterceptor`.

### Authentication

1. `POST /llu/auth/login` returns `data.authTicket.token` (a JWT) and `data.authTicket.expires`
   (epoch seconds). Tokens are valid for about 6 months (`duration` = 15 552 000 000 ms).
2. Every later call sends `Authorization: Bearer <token>` and `Account-Id`.
3. Most authenticated responses include a refreshed `ticket` (`token`, `expires`, `duration`).
   GlucoChart stores it after every call, so the session keeps renewing itself.
4. An HTTP `401` means the token is no longer valid; the user must sign in again.

### Response envelope

```json
{
  "status": 0,
  "data": { },
  "ticket": { "token": "<token>", "expires": 1700000000, "duration": 15552000000 }
}
```

| `status` | Meaning |
|---|---|
| `0` | OK |
| `4` | Login worked, but a step is required first (e.g. accepting new terms of use). See [login](#post-lluauthlogin). |
| Other | Error. GlucoChart shows a generic failure for these. |

Errors outside the envelope are also possible, e.g. `{"message": "Not Found"}` with HTTP 404, or
`{"message": "missing or malformed jwt"}` with HTTP 400.

### Glucose measurement object

Used in `connections`, `graph` and `logbook` responses.

```json
{
  "FactoryTimestamp": "12/7/2026 2:57:07 PM",
  "Timestamp": "12/7/2026 3:57:07 PM",
  "type": 1,
  "ValueInMgPerDl": 124,
  "TrendArrow": 3,
  "TrendMessage": null,
  "MeasurementColor": 1,
  "GlucoseUnits": 0,
  "Value": 6.9,
  "isHigh": false,
  "isLow": false
}
```

| Field | Meaning |
|---|---|
| `FactoryTimestamp` | Measurement time in **UTC**, format `M/d/yyyy h:mm:ss a` (US locale). GlucoChart uses this one. |
| `Timestamp` | Same moment in the sharing phone's local time, **without** a time zone. Not reliable for calculations. |
| `ValueInMgPerDl` | Value in mg/dL. |
| `Value` | Value in the patient's unit (`GlucoseUnits`). |
| `GlucoseUnits` | `0` = mmol/L, `1` = mg/dL. |
| `TrendArrow` | `1` falling fast, `2` falling, `3` stable, `4` rising, `5` rising fast. Missing in `graphData` points. |
| `MeasurementColor` | `1` in range, `3` high, `4` low (seen in logbook alarms). Other values are not confirmed. |
| `isHigh` / `isLow` | High/low flags. In logbook entries they stay `false` even on alarm entries. |
| `type` | Logbook: `1` = reading, `3` = alarm. Graph points use `0`. |
| `alarmType` | Logbook alarms only: `1` = low, `2` = high. |

---

## Supported APIs (used by GlucoChart)

### POST /llu/auth/login

Signs in with the LibreLinkUp account's email and password. No `Authorization` header.

Request:

```json
{ "email": "user@example.com", "password": "…" }
```

The response comes in one of three shapes:

1. **Success** (`status: 0`):
   ```json
   {
     "status": 0,
     "data": {
       "user": { "id": "…", "firstName": "…", "lastName": "…", "email": "…", "country": "NL",
                 "uiLanguage": "en-US", "accountType": "pat", "uom": "0", "dateFormat": "2",
                 "timeFormat": "2", "consents": { "llu": { "policyAccept": 0, "touAccept": 0 } } },
       "messages": { "unread": 0 },
       "notifications": { "unresolved": 0 },
       "authTicket": { "token": "<token>", "expires": 1700000000, "duration": 15552000000 },
       "invitations": null,
       "trustedDeviceToken": ""
     }
   }
   ```
   The user object also carries personal data (two-factor contacts, date of birth, medical practice,
   devices). GlucoChart keeps only the profile fields it needs and masks the rest in debug logs.
2. **Region redirect** (`status: 0`): `{"status": 0, "data": {"redirect": true, "region": "eu"}}`.
   Repeat the login on `https://api-{region}.libreview.io`.
3. **Terms to accept** (`status: 4`):
   `{"status": 4, "data": {"step": {"type": "tou", "componentName": "AcceptDocument"}, "user": {…}, "authTicket": {…}}}`.
   A token comes back too, but data access needs the terms accepted first. GlucoChart shows "accept the
   new terms in the LibreLinkUp app" and never accepts them itself.

Notes:

- `data.invitations` stayed `null` even while the official app showed a pending sharing invitation
  for the same account (observed 2026-12-07). Pending invitations can't be read from this field.
- `consents.llu.touAccept` is when the account accepted the terms of use (epoch seconds).

GlucoChart: `LoginApi.login`, `LoginRepositoryImpl`.

### GET /llu/connections

Lists the patients who share their data with this account, each with their latest measurement
(updated about every minute).

```json
{
  "status": 0,
  "data": [
    {
      "id": "{connectionId}",
      "patientId": "{patientId}",
      "firstName": "…",
      "lastName": "…",
      "targetLow": 70,
      "targetHigh": 180,
      "uom": 0,
      "glucoseMeasurement": { "…": "see Glucose measurement object" },
      "glucoseItem": { "…": "same as glucoseMeasurement" },
      "glucoseAlarm": null,
      "sensor": { "sn": "…", "a": 1700000000, "w": 60, "pt": 3 },
      "alarmRules": { "h": { "th": 240 }, "l": { "th": 70 }, "f": { "th": 55 } },
      "patientDevice": { "ll": 68, "hl": 216, "alarms": true }
    }
  ],
  "ticket": { "…": "…" }
}
```

- `targetLow` / `targetHigh` are always in mg/dL.
- An empty `data` list means nobody shares with this account. This happens when the patient stops
  sharing; after the patient invites again and the invitation is accepted in the official app, the
  connection returns with the same `patientId`.

GlucoChart: called every 60 seconds by the refresh loop; caches the patient list and targets, and
stores the selected patient's latest reading. `ConnectionsApi.connections`.

### GET /llu/connections/{patientId}/graph

The chart data for one patient.

```json
{
  "status": 0,
  "data": {
    "connection": { "…": "same object as in /llu/connections" },
    "activeSensors": [ { "sensor": { }, "device": { } } ],
    "graphData": [ { "…": "Glucose measurement object, one per 15 minutes" } ]
  },
  "ticket": { "…": "…" }
}
```

- `graphData` covers about the last 12 hours in 15-minute steps and stops up to 15 minutes before the
  latest measurement. The latest value is only in `data.connection.glucoseMeasurement`.
- GlucoChart appends the latest measurement to the chart and stores all points in Room, so the tile can
  draw the chart without the network. It's fetched once per patient by the refresh loop and when the
  main screen opens.

GlucoChart: `ConnectionsApi.graph`, `GlucoseRepositoryImpl.loadGraph`.

### GET /llu/connections/{patientId}/logbook

About the last two weeks of logbook entries, **newest first**: readings the patient scanned and the
alarms that went off.

```json
{
  "status": 0,
  "data": [
    { "FactoryTimestamp": "…", "type": 3, "alarmType": 1, "ValueInMgPerDl": 69, "Value": 3.8,
      "MeasurementColor": 4, "TrendArrow": 2, "GlucoseUnits": 0, "isHigh": false, "isLow": false },
    { "FactoryTimestamp": "…", "type": 1, "ValueInMgPerDl": 161, "Value": 8.9,
      "MeasurementColor": 1, "TrendArrow": 3, "GlucoseUnits": 0, "isHigh": false, "isLow": false }
  ],
  "ticket": { "…": "…" }
}
```

- `type` `1` = reading, `3` = alarm; `alarmType` `1` = low, `2` = high.
- GlucoChart shows it on the Logbook screen, and the refresh loop checks it every 60 seconds: each
  new entry sends a normal, high or low notification.

GlucoChart: `ConnectionsApi.logbook`, `LogbookRepositoryImpl`.

---

## Unsupported APIs

Known endpoints that GlucoChart doesn't call. "Checked" means this project sent a read-only request
with a real session on 2026-12-07; write requests were never sent.

| Endpoint | What it does | Status |
|---|---|---|
| `POST /auth/continue/tou` | Accepts the terms of use after a `status: 4` login. | Documented in the OpenAPI spec. Not used on purpose: the watch must not accept legal terms on the user's behalf. |
| `GET /user` | The signed-in user's data, same shape as the login's `data` (user, messages, notifications, `invitations`, auth ticket). | Checked: works on the global server. On the EU server it answered HTTP 400 "missing or malformed jwt". `invitations` was `null` here too, despite a pending invitation. |
| `GET /account` | Account details (`data.user`) plus a refreshed `ticket`. | Checked: works on the global and EU servers. Nothing beyond the login data. |
| `GET /llu/config/country?country={XX}` | App configuration for a country: `regionalMap` (per-region `lslApi` and `socketHub` URLs), `MinVersion`, feature flags, alarm feature versions, current terms of use and privacy policy document links and versions, password rules, heartbeat interval. | Checked: works without needing anything account-specific. Useful to know the current terms version and the regional servers. |
| `GET /llu/notifications/settings/{connectionId}` | Per-connection notification settings (listed in the OpenAPI spec without a real description). | Checked: HTTP 404 "Not Found" with the connection's `id`. Possibly removed or needs a different id. |
| `GET /llu/connections/{patientId}/graph?minutes={N}` | A `graph` variant limited to the last N minutes (with a `_t` cache-buster). | Not verified: mentioned only in comments on the community gist. |
| `https://api-{region}.libreview.io/poll/` (`socketHub`) | A polling/socket server listed in the country config. The official app likely gets alarms and pending invitations from here. | Not documented anywhere found; paths unknown. Not tried. |
| `POST https://api-{region}.libreview.io/lsl/api/measurements` | Uploads insulin doses or notes to the patient's account. | Unconfirmed, from gist comments only. A write call on the patient's data: don't use. |
| `PUT /lsl/api/nisperson` | Unknown; acts on the patient's own account. | Unconfirmed, from gist comments only. One commenter says it stopped data uploads until they signed out and in again: don't use. |

Not found anywhere:

- **Pending sharing invitations.** The official app shows them, but neither `invitations` (login,
  `/user`) nor any known endpoint returned them. They're probably delivered through the undocumented
  polling server or push notifications.
- **Accepting or rejecting an invitation.** No endpoint is known; accept it in the official app.
- **A push or streaming API for new readings.** Clients poll `/llu/connections`; the official app
  reports a heartbeat interval of 2 100 000 ms (35 minutes) in the country config.

---

## Sources

- [khskekec: LibreLinkUp HTTP dump (GitHub gist)](https://gist.github.com/khskekec/6c13ba01b10d3018d816706a32ae8ab2):
  login, connections and graph requests, required headers; its comments cover the region redirect,
  the `Account-Id` header and the `/lsl/api` calls.
- [FokkeZB/libreview-unofficial (GitHub, archived)](https://github.com/FokkeZB/libreview-unofficial)
  and its [OpenAPI spec `LibreView.yaml`](https://raw.githubusercontent.com/FokkeZB/libreview-unofficial/refs/heads/main/reference/LibreView.yaml):
  login response shapes (success, redirect, terms), `/auth/continue/tou`, `/user`, `/account`,
  `/llu/config/country`, `/llu/notifications/settings/{connectionId}`, logbook.
- [LibreView Unofficial API Documentation (Stoplight)](https://libreview-unofficial.stoplight.io):
  the same spec as an interactive page.
- [PyLibreLinkUp documentation](https://pylibrelinkup.readthedocs.io/en/stable/api/pylibrelinkup.html):
  Python client; describes `graph` (about 12 hours), `latest`, `logbook` (about 14 days) and the
  account-id hash.
- [DiaKEM/libre-link-up-api-client (GitHub)](https://www.github.com/DiaKEM/libre-link-up-api-client):
  Node.js client for the same API.
- [libre_link_up_api_client (Rust crate)](https://docs.rs/crate/libre_link_up_api_client/0.3.2):
  lists the regional servers.
- Observations in this project: responses captured from the watch app with a real account on
  2026-12-05 and 2026-12-07 (logbook format, empty connections after sharing stopped, `invitations`
  staying `null`, the read-only checks of unsupported endpoints). Personal data was not kept.
