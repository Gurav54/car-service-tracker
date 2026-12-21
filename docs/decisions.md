# Design Decisions

Why we chose each thing in this project, in simple words.
Each decision has: **what we chose**, **why**, **an example**, and **the downside** (nothing is free).

---

## 1. Monorepo: all services in one Git repo

**What we chose:** One repo (`car-service-tracker`). Each service is a folder inside it (`user-service`, later `vehicle-service`, ...).

**Why:** Everything is in one place. The root `pom.xml` decides the versions (Java, Spring Boot) for all services.

**Example:** We want to upgrade Spring Boot. We change the version **once** in the root `pom.xml`, and all 7 services get it. With 7 separate repos, we would change it 7 times, and maybe forget one.

**Downside:** If many teams worked on this, they could not each have their own repo.

**Careful:** Monorepo is **not** a monolith. Each service still runs alone, in its own container.

---

## 2. Database per service

**What we chose:** Each service has its own database: `user_db`, `vehicle_db`, and so on.

**Why:** A service should only touch its own data. Then changing one service does not break another.

**Example:** Vehicle service needs the user's name. It does **not** read the `users` table directly. It asks User service through its API.

**Downside:** We can't do a simple SQL `JOIN` across two services.

---

## 3. Flyway + `ddl-auto: validate`

**What we chose:** We write every table change as a numbered SQL file (`V1__create_users_table.sql`, `V2__...`). Flyway runs them. Hibernate only **checks** that the tables match our Java classes.

**Why:** Every DB change is saved in Git, like code. The laptop, test server and production all get the same tables.

**Example:** Next month we need a `phone` column. We add `V2__add_phone_to_users.sql`. On the next start, Flyway runs only V2. If our Java entity has a field the table doesn't have, the app stops at startup and tells us.

**Downside:** Every small DB change needs a new file. And never edit a file that already ran.

---

## 4. UUID as the ID

**What we chose:** User IDs look like `3f2a9c1e-...` instead of `1, 2, 3`.

**Why:** Nobody can guess other users' IDs.

**Example:** With number IDs, a hacker sees `/users/5` and simply tries `/users/6`, `/users/7`. With UUIDs, guessing is practically impossible.

**Downside:** IDs are long and harder to read in logs.

---

## 5. CITEXT email + UNIQUE rule in the database

**What we chose:** The `email` column ignores capital letters, and the DB does not allow the same email twice.

**Why:** `Akash@Test.com` and `akash@test.com` are the same person.

**Example:** Someone signs up as `akash@test.com`. Later someone tries `AKASH@TEST.com`. The DB says "already exists" and we return 409.

**Downside:** CITEXT only exists in PostgreSQL, and the entity needs `columnDefinition = "citext"`.

---

## 6. `Instant` for dates and times

**What we chose:** We save time as `Instant` (always UTC) in a `TIMESTAMPTZ` column.

**Why:** UTC is one clock for the whole world, so the server's location never changes the saved value.

**Example:** You sign up in India at 2:00 PM. The DB saves 8:30 AM UTC. The server can be in Mumbai or the USA: the saved value is the same. When we show it to you, we convert it back to 2:00 PM India time.

**Downside:** When a user filters "show records of 5 December", we must convert that day using **their** time zone first.

---

## 7. DTOs (Java records), never send the entity

**What we chose:** The API takes `SignupRequest` and returns `UserResponse`. It never sends the `Users` entity itself.

**Why:** We decide exactly what goes in and out.

**Example:** The entity has `passwordHash`. If we returned the entity, the hash would go to the client. Also, a user could send `"role": "ADMIN"` and make himself admin. The DTO has no such fields, so both problems are gone.

**Downside:** One small extra step to convert entity to DTO (`UserResponse.from(user)`).

---

## 8. Save enums as text (`EnumType.STRING`)

**What we chose:** The role is saved as `"USER"` / `"ADMIN"`, not as `0` / `1`.

**Why:** Numbers break when the enum order changes.

**Example:** Enum is `USER, ADMIN`, so ADMIN is saved as `1`. Later someone adds `MANAGER` at the top: `MANAGER, USER, ADMIN`. Now `1` means USER, and every old admin silently becomes a normal user.

**Downside:** Text takes a little more space than a number.

---

## 9. Constructor injection

**What we chose:** Services get their dependencies through the constructor (`final` fields + Lombok `@RequiredArgsConstructor`), not `@Autowired` on fields.

**Why:** The dependency can't be missing or changed later, and testing is easy.

**Example:** In a test we just write `new UserService(fakeRepository, fakeEncoder)`. No need to start Spring.

**Downside:** None really.

---

## 10. One error format: `ProblemDetail`

**What we chose:** All errors come back in the same JSON shape, from one class (`GlobalExceptionHandler`).

**Why:** The frontend can handle every error the same way.

**Example:**
```json
{ "status": 400, "title": "Invalid request", "detail": "Validation failed",
  "errors": { "password": "Password must be between 8 and 72 characters" } }
```

**Downside:** None really.

---

## 11. BCrypt for passwords

**What we chose:** We never save the real password, only its BCrypt hash.

**Why:** Hashing is one-way. Even if someone steals the database, they can't get the passwords back.

**Example:** `secret123` is saved as `$2a$10$N9qo8u...`. At login we hash the typed password again and compare the two hashes.

**Downside:** Hashing is slow on purpose, so each login uses a bit of CPU. That slowness is what stops attackers from trying millions of guesses.

---

## 12. Stateless JWT login, signed with RS256 (next steps)

**What we chose:** After login, the user gets a token. The token itself says who the user is and their role. Only User service can **create** tokens (private key). Every other service can **check** them (public key).

**Why:** No service has to ask the database "who is this?" on every request.

**Example:** Like an Aadhaar card: your details are printed on it with an official stamp. A guard just checks the stamp, and doesn't need to call the office.

**Downside:** A token can't be cancelled before it expires. So tokens will live only about 15 minutes, and we'll add refresh tokens.

---

## 13. CSRF protection turned off

**What we chose:** `csrf.disable()` in `SecurityConfig`.

**Why:** CSRF attacks work through **cookies**, because the browser sends cookies by itself. Our token goes in a **header**, which the browser never adds by itself.

**Example:** A bad website can make your browser send your bank's cookie. It can't make your browser add our `Authorization: Bearer ...` header.

**Downside:** If we ever move the token into a cookie, we must turn CSRF protection back on.

---

## 14. Postgres on port 5433 (not 5432)

**What we chose:** Docker Postgres uses laptop port **5433** (`"5433:5432"`).

**Why:** My laptop already runs a local Postgres on 5432. The app was talking to the wrong database and failed with "password authentication failed".

**Example:** `localhost:5433` goes to Docker Postgres, `localhost:5432` goes to the laptop's own Postgres. Both run happily together.

**Downside:** One non-default port to remember.

---

## 15. Java 21 + Spring Boot 4.2 + Spring Cloud 2026.0

**What we chose:** The newest stable versions.

**Why:** It's what new projects use, it looks good on a resume, and Java 21 has virtual threads for our multithreading phase.

**Example:** start.spring.io now offers only Boot 4.x, so this is the current standard.

**Downside:** Fewer online tutorials than Boot 3 for some topics.
