# Learning Log: Car Service Tracker

Meri diary: har step mein kya banaya, kyun banaya, kya galtiyan hui, aur kya yaad rakhna hai.
Har step ke baad yahan update karna, aur code ke saath hi commit karna.

---

## Poora plan (big picture)

```mermaid
flowchart TD
    C[Client: web / app] --> G[API Gateway<br/>routing + JWT check]
    G --> U[User service]
    G --> V[Vehicle service]
    G --> S[Service record service]
    G --> R[Report service]
    S -. event .-> K[(Kafka)]
    R -. event .-> K
    RM[Reminder service<br/>daily scheduler] -. due-date event .-> K
    K -. consume .-> N[Notification service<br/>mail + retry]
    N --> M[Mail server]
```

- **Upar (solid lines):** sync REST. User wait karta hai, turant jawab.
- **Neeche (dotted):** async Kafka events. Kaam background mein hota hai.
- Har service ka **apna database**.

---

## Step 0: Project setup aur local infra

**Kya banaya**
- Root folder `car-service-tracker` = **monorepo** (saari services ek repo mein).
- Root `pom.xml` = parent: Java version, Spring Boot aur Spring Cloud versions yahin se.
- `docker-compose.yml`: PostgreSQL 16, Kafka (KRaft mode, Zookeeper nahi), Kafka UI.
- `infra/postgres/init.sql`: pehli baar har service ka alag database banata hai (`user_db`, `vehicle_db`, ...).

```mermaid
flowchart LR
    subgraph Laptop
        IDE[Spring Boot services<br/>Eclipse se run]
        subgraph Docker Compose
            PG[(PostgreSQL 16<br/>6 databases)]
            KF[(Kafka KRaft)]
            KUI[Kafka UI :8090]
        end
    end
    IDE -- localhost:5433 --> PG
    IDE -- localhost:9092 --> KF
    KUI --> KF
```

**Galtiyan aur fix**
| Galti | Error / lakshan | Fix |
|---|---|---|
| Docker Desktop band tha | `failed to connect to the docker API ... dockerDesktopLinuxEngine` | Docker Desktop kholo, `docker version` mein **Server** section dikhna chahiye |
| Laptop par pehle se local Postgres 5432 par chal raha tha | `password authentication failed for user "cst"` (app galat Postgres se baat kar rahi thi) | Docker Postgres ko host port **5433** par shift kiya: `"5433:5432"` |

**Yaad rakhna**
- Port mapping = `"HOST:CONTAINER"`. Container ke andar Postgres hamesha 5432, hum sirf laptop ka darwaza badalte hain.
- `init.sql` **sirf pehli baar** chalti hai (jab volume khaali ho). `docker compose down -v` volume aur data dono mita deta hai.
- Monorepo != monolith. Code ek repo mein, lekin har service alag jar / container / deploy.

---

## Step 1: user-service module

**Kya banaya**
- start.spring.io se `user-service` banaya (Spring Boot **4.2.0**, Java 21), phir use root project ka child module banaya.
- Spring Cloud version **2026.0.0** (Initializr mein Gateway add karke compatible version dekha).
- `application.yml`: port 8081, `user_db`, `ddl-auto: validate`, `open-in-view: false`, actuator health.

```mermaid
flowchart TD
    SB[spring-boot-starter-parent<br/>saare library versions] --> ROOT[Root pom<br/>Java 21, modules list]
    ROOT --> US[user-service pom<br/>sirf dependencies, version nahi]
    ROOT -.-> NEXT[vehicle-service, ...<br/>baad mein]
```

**Galtiyan aur fix**
| Galti | Kya hua | Fix |
|---|---|---|
| Initializr standalone project deta hai | Parent seedha Spring Boot tha | Child pom mein `<parent>` = root project |
| `<root project>` tag + khaali `<relativePath/>` | Maven parent ko repository mein dhundta | Sahi tag `<parent>`, relativePath hataya (default `../pom.xml`) |
| Package name mein hyphen (`com.user-service`) | Java package mein `-` allowed nahi | `com.akash.cst.user` |
| Unzip se folder do baar nested (`user-service/user-service`) | Maven module nahi mila | Andar ka saaman ek level upar |
| Root pom mein `<module>` comment mein | Eclipse ne alag project nahi samjha | Module uncomment, Maven > Update Project |
| `mvnw` har module mein | Wrapper sirf root par chahiye | Module se hataya |

**Yaad rakhna**
- Child pom mein dependency ka **version nahi** likhte, parent se aata hai.
- `${DB_URL:jdbc:postgresql://localhost:5433/user_db}` = env variable mile to woh, warna default. Cloud par sirf env variable badlega, code nahi.
- `open-in-view: false` = DB connection sirf service layer tak khula.

---

## Step 2: users table, entity, repository

**Kya banaya**
- Flyway `V1__create_users_table.sql`: UUID id, CITEXT email (case-insensitive), `UNIQUE` + `CHECK` constraints, `is_active`, `TIMESTAMPTZ`.
- `Users` entity (Lombok `@Getter`, `Instant` dates, `@PrePersist/@PreUpdate`), `Role` enum, `UserRepository`.

```mermaid
flowchart TD
    A[App start] --> B[Flyway: flyway_schema_history check]
    B --> C{Nayi migration file?}
    C -- haan --> D[Chalao, register mein likho]
    C -- nahi --> E[Skip]
    D --> F[Hibernate validate:<br/>entity == table?]
    E --> F
    F -- match --> G[Tomcat start]
    F -- mismatch --> H[App fail: galti startup par hi pakdi]
```

**Galtiyan aur fix**
| Galti | Kyun galat | Fix |
|---|---|---|
| SQL: `CITEXT` extension enable nahi | `type "citext" does not exist` | `CREATE EXTENSION IF NOT EXISTS citext;` |
| SQL: email par UNIQUE nahi, password/role nullable, trailing comma, typo `updted_at` | Duplicate data, NULL data, syntax error | Constraints + NOT NULL + typo fix |
| Entity: `Integer id` jabki DB mein UUID | Type mismatch | `UUID id` |
| `updatedAt` par `name="created_at"` | Ek column do fields par, crash | `updated_at` |
| `@Enumerated` nahi lagaya | Default ORDINAL (0/1), text column se mismatch | `@Enumerated(EnumType.STRING)` |
| `java.util.Date` | Purana, mutable, timezone confusion | `Instant` |
| Timestamps set nahi kiye | Hibernate INSERT mein NULL bhejta hai, DB default nahi lagta | `@PrePersist` / `@PreUpdate` |
| Email par `columnDefinition` nahi | validate: String = varchar, DB = citext | `@Column(columnDefinition = "citext")` |
| `pom.xml` mein `<plugin>` bina `<plugins>` ke | Invalid build, `mvn package` fail | `<plugins>` wrapper + spring-boot-maven-plugin |
| `Role` enum mein 6 roles, DB CHECK mein 2 | Save par DB error | Enum = DB (USER, ADMIN). Naya role = V2 migration |
| Constructor mein id aur timestamps | Galat values set ho sakti thi | Sirf email, passwordHash, fullName |
| Repository bani hi nahi | Log: `Found 0 JPA repository interfaces` | `UserRepository extends JpaRepository<Users, UUID>` |

**Yaad rakhna**
- Jo migration chal chuki hai, use **kabhi edit mat karo**. Badlaav = nayi file (V2, V3...). Purani files kabhi delete nahi.
- Entity par `@Data` kabhi nahi (equals/hashCode/toString ki problems). `@Getter` + protected no-arg constructor.
- `Instant` = UTC mein ek pakka pal. Sirf date chahiye (PUC expiry) to `LocalDate`.

---

## Step 3: Signup API

**Kya banaya**
- DTOs (Java `record`): `SignupRequest` (validation ke saath), `UserResponse` (password kabhi nahi).
- `PasswordConfig`: BCrypt `PasswordEncoder` bean.
- `EmailAlreadyExistsException`, `UserService.signup()`, `UserController` (201 + Location), `GlobalExceptionHandler` (ProblemDetail).

```mermaid
flowchart TD
    R[POST /api/users/signup] --> V[SignupRequest + @Valid]
    V -- invalid --> E400[400 Validation failed]
    V --> S[UserService]
    S -- email exists --> E409[409 Conflict]
    S --> H[BCrypt hash]
    H --> DB[(users table<br/>UNIQUE email)]
    DB -- race: duplicate --> E409b[409 via DataIntegrityViolation]
    DB --> OK[201 Created + UserResponse]
```

**Galtiyan aur fix**
- Bean method ka naam class jaisa (`PasswordConfig()`) / typo. Method ka naam hi bean ka naam hota hai, isliye `passwordEncoder()`.
- `Boolean existsByEmail` → `boolean` (yes/no kabhi null nahi).

**Postman tests (sab pass)**
| Test | Result |
|---|---|
| Naya signup | 201, UUID id, password nahi |
| Same email dobara | 409 |
| `AKASH@TEST.com` | 409 (CITEXT) |
| Password `123` | 400 + `errors.password` |
| DB check | `$2a$10$...` hash |

**Yaad rakhna**
- Hashing **one-way** hai, decrypt nahi hota. Login par `matches()` dobara hash karke compare karta hai (salt hash ke andar hi hota hai).
- Java ka `existsByEmail` check = achha message. DB ka UNIQUE = asli guarantee (race condition).
- `@Transactional` RuntimeException par rollback, checked exception par commit.

---

## Step 4.1: Spring Security setup

**Kya banaya**
- `spring-boot-starter-security` (BCrypt bhi isi ke saath aata hai, alag crypto dependency hata di).
- `SecurityConfig`: CSRF off, STATELESS, form login / basic off, kuch URLs khule, baaki band.

```mermaid
flowchart TD
    R[Request] --> F[SecurityFilterChain]
    F --> P{URL permitAll list mein?}
    P -- haan: signup, /api/auth/**, health, /error --> C[Controller]
    P -- nahi --> A{Logged in?}
    A -- nahi --> U[401]
    A -- haan --> C
```

**Yaad rakhna**
- Sirf dependency add karte hi har endpoint band (401) ho jaata hai.
- `/error` ko permitAll rakho, warna asli error (500) ki jagah jhootha 401 dikhta hai.
- Koi login method set na ho to Spring default **403** deta hai. Isliye `HttpStatusEntryPoint(401)`.
- CSRF disable isliye safe hai kyunki token header mein jaata hai, cookie mein nahi.

---

## Git setup

- `git init` **root** folder mein (monorepo), `user-service` mein nahi.
- `.gitignore` mein `target/`, `.settings/`, `.classpath`, `.project`.
- GitHub repo banate waqt README / .gitignore / license **off**, warna pehla push reject.
- Commit message format: `feat(user-service): ...`, `docs: ...`, `fix: ...`

---

## Next

- **4.2** RSA key pair + `JwtEncoder` / `JwtDecoder`
- **4.3** `UserDetailsService` + `AuthenticationManager`
- **4.4** `POST /api/auth/login` → access token
- **4.5** `GET /api/users/me` (protected) + test
