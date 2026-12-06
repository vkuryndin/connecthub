# Users API

| Method and path | Access requested from Security | Success |
| --- | --- | --- |
| POST /api/auth/register | Public | 201, own profile |
| POST /api/auth/login | Public, owned by Security | Defined by Security |
| GET /api/users/me | Authenticated | 200, own profile |
| PUT /api/users/me | Authenticated | 200, updated own profile |
| GET /api/users/{id} | Authenticated | 200, profile |
| GET /api/users/search?q=ann&page=0&size=20 | Authenticated | 200, paged profiles |

Registration accepts `username`, `email`, `password`, `displayName` and optional
`referralCode`. Username and email are stored in lowercase. Usernames contain
3–32 ASCII letters, digits or underscores. Passwords require at least eight
characters and at most 72 UTF-8 bytes. Missing, null and blank referral codes
all select ordinary registration.

Profiles expose `id`, `username`, `displayName` and `bio`. Own profiles also
include `email`. PUT replaces the display name and bio. A missing or null bio
clears it. Search matches username or display name by case-insensitive
substring and orders by username and ID. Results contain `items`, `page`,
`size`, `totalElements` and `totalPages`. Page size is 1–100.

Validation errors return 400, an unknown profile returns 404, and a duplicate
username or email returns 409. Errors use the shared ProblemDetail format.
The registration response contains the created profile. Login and token issuance
are handled by Security.

## Security handoff

Please grant `permitAll` to `/swagger-ui/**`, `/swagger-ui.html`,
`/v3/api-docs/**` and `/actuator/health`, and confirm the public POST routes
`/api/auth/register` and `/api/auth/login`. Confirm that a verified request
exposes the canonical username through `Principal.getName()`. Login can use
`UserRepository.findByUsername` or `findByEmail` after applying the same
lowercase normalization with `Locale.ROOT`. Use the shared `PasswordEncoder`
bean. Until that bean is supplied, registration stores hashes using Spring's
delegating encoder (bcrypt with the `{bcrypt}` prefix).

## Referral and friendship handoff

The referral module should supply a Spring bean implementing
`ReferralRegistration.redeem(code, newUserId)`. It receives a trimmed code
with its original case and the persisted bigint user ID. Validate and record
the redemption in the registration transaction, protecting single-use codes
against concurrent redemption if applicable. Throw `ReferralRegistration.InvalidCode`
for unknown or unusable codes. Registration then returns 400 and rolls back
the account. A nonblank code returns 503 while no referral bean is wired.

Use `users.id` (bigint / Java Long) for foreign keys. The users table is
created by `V1__create_users.sql`. Subsequent module migrations need distinct
versions.
