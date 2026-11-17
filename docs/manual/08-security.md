# 8. Security

## Authentication

Configured in `config/SecurityConfig` (Spring Security 5.3, `WebSecurityConfigurerAdapter`). Two
authentication sources are tried in order:

1. **Users configured on the server** (in-memory, `{noop}` passwords) until the LDAP integration
   (CBS-1150).
2. **Staff users managed in the application** (`STAFF_USER` table, bcrypt hashes) through
   `StaffDirectory`, which implements `UserDetailsService` (4.10).

Customer logins must have a matching `CUSTOMER.USERNAME`; that is how a login is tied to its accounts.

| Mechanism | Used by |
|---|---|
| Form login at `/login`, session cookie (`JSESSIONID`), 15-minute session timeout | browsers |
| HTTP Basic | API clients, scripts, the card network |
| Logout | `POST /logout` (with CSRF token), then `/login?logout` |

## Users

| Username | Password | Roles | Source | Notes |
|---|---|---|---|---|
| admin | admin123 | ADMIN, TELLER | server config | back office |
| teller1, teller2 | teller123 | TELLER | server config | branch |
| jdoe | password | CUSTOMER | server config | John Doe: 1002003001, 1002003002 |
| asmith | password | CUSTOMER | server config | Alice Smith: 1002003003, 1002003008 (frozen) |
| kmensah | password | CUSTOMER | server config | Kwame Mensah: 1002003004, 1002003007 |
| mgarcia | password | CUSTOMER | server config | Maria Garcia: 1002003006 |
| atlasops | password | CUSTOMER | server config | Atlas Logistics Ltd: 1002003005 |
| cardnet | cardnet123 | NETWORK | server config | card network; `/api/network/**` only |
| sowusu | Welcome2026 | TELLER, SUPERVISOR | `STAFF_USER` | approval limit 100,000.00 |
| nadjei | Welcome2026 | TELLER | `STAFF_USER` | approval limit 10,000.00 |
| lbaptiste | Welcome2026 | TELLER | `STAFF_USER` | own approval limit 25,000.00 |
| cfrimpong | Welcome2026 | ADMIN, TELLER | `STAFF_USER` | MLRO; approves SARs |

These are development and test credentials. The UAT and MySQL databases get the same staff users from
the 4.10 upgrade scripts.

## Roles

| Role | Granted to | Gives |
|---|---|---|
| `CUSTOMER` | customers | online banking pages and the customer API, own data only |
| `TELLER` | tellers, supervisors, admins | teller workstation, customer and account servicing, approvals, tills, holds |
| `SUPERVISOR` | supervisors (with `TELLER`) | a higher default approval limit |
| `ADMIN` | back office (with `TELLER`) | `/admin/**` pages, admin API, SAR approval, no approval limit by default |
| `NETWORK` | the card network | card authorisation and settlement endpoints |

`SecurityUtils.isStaff()` means TELLER or ADMIN.

## URL rules

Evaluated top to bottom, first match wins (Ant patterns: `*` matches within one path segment, `**`
across segments):

| Pattern | Requirement |
|---|---|
| `/login`, `/css/**`, `/h2-console/**` | public |
| `/api/admin/*` | ADMIN |
| `/admin/**` | ADMIN |
| `/api/customers/**` | TELLER or ADMIN |
| `/api/transactions/deposit`, `/withdraw`, `/reversals` | TELLER or ADMIN |
| `/teller/**` | TELLER or ADMIN |
| `/api/holds/**`, `/api/tills/**`, `/api/approvals/**` | TELLER or ADMIN |
| `/api/network/**` | NETWORK |
| `/api/**` | authenticated |
| everything else | authenticated |

Unauthenticated `/api/**` requests get 401 (`HttpStatusEntryPoint`); pages redirect to `/login`.

## Data access rules

URL rules decide who can reach an endpoint; controllers then decide whose data it may touch:

- `AccountService.canAccess(account)`: staff, or the customer whose username owns the account.
- `SecurityUtils.canActFor(customer)`: staff, or that customer.
- Customer pages (payees, payments, standing orders, cards, messages) look up the customer from the
  login; a staff login is refused there.
- Card self-service addresses cards by their position in the customer's own list, so card numbers do not
  appear in customer URLs.
- Some operations are staff-only inside otherwise open endpoints: issuing cards, unblocking cards,
  changing card limits, opening accounts through the API.

## CSRF and headers

- CSRF protection is on for pages; `/api/**` and `/h2-console/**` are exempt. Forms include the token as
  `_csrf`; the multipart bulk upload sends it in the query string.
- A CSRF token belongs to the session. Resubmitting a form after the session has changed (for example a
  second login in another tab) gives **403**.
- `X-Frame-Options: SAMEORIGIN` (needed by the H2 console).

## Staff user management (4.10)

- Admins create staff users at `/admin/staff` with role and optional approval limit. A temporary password
  (6 letters + 4 digits) is shown once.
- Users with a temporary password are redirected to `/staff/password` from the dashboard, teller, admin,
  account, loan and bulk pages until they choose a password of at least 10 characters with letters and
  digits (`StaffPasswordConfig`).
- Five consecutive wrong passwords lock a staff user (`AuthenticationFailureBadCredentialsEvent`); a
  successful login resets the counter. Admins unlock, disable and reset passwords. An admin cannot
  change their own status.
- Usernames of the server-configured users, the dev customers and system users (`system`, `batch`,
  `standing-order`) are reserved.

## Maker-checker and approval limits

- Requests listed in [Business rules](03-business-rules.md#315-approvals-maker-checker) are executed only
  after a second member of staff approves them; the maker cannot approve their own request.
- **Approval limits (IA-2026-04):** a request whose amount is above the approver's limit is refused.
  Defaults by role (`StaffDirectory.ROLE_LIMITS`): TELLER 10,000.00, SUPERVISOR 100,000.00, ADMIN none.
  A staff user can have their own limit. Server-configured users get their role's default.
- SARs can only be approved by an ADMIN.

## Audit

`AuditService` writes `AUDIT_LOG` in a separate transaction for lockouts, staff
changes, approvals and all money movements. Viewable at `/admin/audit`.

## Known limitations

Recorded for the security review; see also the [modernisation roadmap](../migration-roadmap.md):

- Server-configured users have clear-text (`{noop}`) passwords and never lock.
- The H2 console is enabled in dev and UAT and linked from the header ("DB").
- Card numbers are stored and returned in full (`CARD.CARD_NUMBER`, `/api/cards`).
- No rate limiting, no MFA, no password expiry.
- HTTP only; TLS is expected to be terminated in front of the application.
