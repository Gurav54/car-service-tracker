# Interview Q&A

Short answers from building this project. Revise before interviews.

## Architecture

**Q: Monolith vs monorepo?**
A monolith is one application, one deployable. A monorepo is one Git repository holding many projects. This project is microservices kept in a monorepo: each service still has its own jar, container, database and deployment.

**Q: When monorepo, when polyrepo?**
Monorepo: one team, shared versions or code, changes that touch several services at once. Polyrepo: separate teams own separate services, independent release cycles, restricted access.

**Q: Why database per service?**
So services can change and scale independently. If two services share tables, a schema change in one can break the other.

## Spring Boot and JPA

**Q: Why does a child pom not specify dependency versions?**
The parent (root pom, which inherits `spring-boot-starter-parent`) manages them in one place.

**Q: Flyway: what and why?**
Versioned SQL migrations (`V1__...sql`, `V2__...sql`) run in order at startup; `flyway_schema_history` records which ran, so each runs once. Never edit or delete an applied migration; add a new one.

**Q: `ddl-auto: validate` vs `update`?**
`update` lets Hibernate alter the schema silently and can make wrong or partial changes. `validate` only checks the entity against the table and fails at startup on a mismatch.

**Q: What does `open-in-view: false` do?**
By default the DB connection stays open until the HTTP response is written. Turning it off limits connections to the service layer, avoiding pool exhaustion and hidden lazy-loading queries.

**Q: Why does `@PrePersist` set timestamps when the DB has `DEFAULT now()`?**
Hibernate includes every mapped column in the INSERT, sending NULL, so the DB default never applies.

**Q: `EnumType.ORDINAL` vs `STRING`?**
ORDINAL stores 0, 1, 2; adding or reordering enum values silently changes the meaning of old rows. STRING stores the name.

**Q: Why not `@Data` on an entity?**
It generates `equals/hashCode/toString` over all fields: lazy relations can trigger extra queries or infinite loops, and a changing `id` breaks hash-based collections.

**Q: `Date` vs `LocalDateTime` vs `Instant`?**
`java.util.Date` is legacy and mutable. `LocalDateTime` has no time zone. `Instant` is an exact moment in UTC, which maps to `TIMESTAMPTZ`.

## API design and errors

**Q: Why return 201 on signup?**
A new resource was created. 201 plus a `Location` header tells the client where it lives.

**Q: Why use DTOs instead of returning the entity?**
To control exactly what goes in and out: no `password_hash` in responses, and clients can't set fields like `role`.

**Q: You check `existsByEmail`, so why also handle `DataIntegrityViolationException`?**
Race condition: two requests at the same moment can both see "not exists". The DB `UNIQUE` constraint stops the second insert; we map that error to 409 too.

**Q: When does `@Transactional` roll back?**
By default on unchecked exceptions (`RuntimeException`, `Error`). On checked exceptions it commits, unless `rollbackFor` is set.

## Security

**Q: Hashing vs encryption?**
Encryption is two-way (decrypt with a key). Hashing is one-way. At login BCrypt re-hashes the given password with the salt stored inside the hash and compares.

**Q: 401 vs 403?**
401: "I don't know who you are" (no or invalid token). 403: "I know you, but you're not allowed".

**Q: Why disable CSRF?**
CSRF abuses cookies the browser sends automatically. With a Bearer token in the `Authorization` header, a malicious site can't attach it.

**Q: What is stateless authentication? Downside?**
The token carries the user's identity and roles and is verified by signature, with no session lookup, so any instance can serve any request. Downside: a token can't be revoked before expiry; use short-lived access tokens plus refresh tokens.

**Q: HS256 vs RS256 for microservices?**
HS256 shares one secret with every service; one leak lets anyone mint tokens. RS256 signs with a private key kept only by the auth service; others verify with the public key.

**Q: Why permit `/error` in the security config?**
Spring forwards exceptions to `/error`. If it is secured, a real 500 shows up as a misleading 401.

**Q: How do you stop one user from reading another user's data? (IDOR)**  *(system design favourite)*
IDOR = Insecure Direct Object Reference, part of OWASP Top 10 (Broken Access Control). Pitch:
"In my vehicle service, every vehicle API takes the vehicle ID from the URL. But I never trust that ID alone. I take the user ID from the JWT, and I fetch the vehicle with both: `where id = :vehicleId and owner_id = :userIdFromToken`. If it doesn't match, I return 404. Otherwise any logged-in user could just change the ID and see someone else's car."
- The token says *who you are*; the ID says *what you want*. The backend checks both together (ownership check).
- For the user's own profile there is no ID in the URL at all: `GET /api/users/me` reads the user ID from the token.

**Q: Why 404 and not 403 for someone else's vehicle?**
403 tells an attacker the vehicle exists but isn't theirs. 404 reveals nothing.

## Docker

**Q: What does `"5433:5432"` mean?**
`HOST:CONTAINER`. Port 5433 on the laptop forwards to 5432 inside the container.

**Q: When does `docker-entrypoint-initdb.d/init.sql` run?**
Only when the data volume is empty, which is the first start. `docker compose down -v` deletes the volume.
