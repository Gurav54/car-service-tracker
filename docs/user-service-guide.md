# User Service – Simple Guide (Hinglish)

> Ye file user-service ko **simple bhasha** mein samjhati hai: kaunsi file kya karti hai, request kaise chalti hai, aur JWT kaise kaam karega.
> Code ke andar comments **English** mein hain (`// Step 1: ...`). Ye file unka **Hinglish explanation** hai.

---

## 1. Big picture – User service kya karti hai?

Real life example: **Society ka security gate** 🏢
- Naya resident aata hai → register hota hai (= **Signup**)
- Resident ko ID card milta hai (= **JWT token**, login par)
- Har baar gate par ID card dikhana padta hai (= har request mein `Authorization: Bearer <token>`)
- Guard sirf card check karta hai, register nahi kholta (= **stateless**, server session nahi rakhta)

```mermaid
flowchart LR
    C[Client<br/>Postman / App] -->|POST /api/users/signup| US[user-service<br/>port 8081]
    C -->|POST /api/auth/login<br/>Step 4.4| US
    US -->|JWT token| C
    C -->|GET /api/users/me<br/>Bearer token| US
    US <--> DB[(Postgres<br/>user_db.users<br/>port 15432)]
```

---

## 2. Folder structure – kaunsi file kya karti hai

```mermaid
flowchart TB
    subgraph web["web (HTTP layer)"]
        UC[UserController]
    end
    subgraph service["service (business logic)"]
        USV[UserService]
    end
    subgraph repo["repository (DB access)"]
        UR[UserRepository]
    end
    subgraph domain["domain (table ka Java roop)"]
        U[Users entity]
        R[Role enum]
    end
    subgraph dto["dto (andar/bahar ka data)"]
        SR[SignupRequest]
        UResp[UserResponse]
    end
    subgraph config["config (setup)"]
        SC[SecurityConfig]
        PC[PasswordConfig]
        JC[JwtConfig]
        RK[RsaKeyProperties]
    end
    subgraph exc["exception"]
        GEH[GlobalExceptionHandler]
        EAE[EmailAlreadyExistsException]
    end
    UC --> USV --> UR --> U
    UC -.uses.-> SR
    USV -.returns.-> UResp
    JC --> RK
```

| File | Kaam (ek line mein) |
|---|---|
| `UserController` | Request leta hai, service ko deta hai, HTTP response (201) bhejta hai. Logic nahi. |
| `UserService` | Asli kaam: email check, password hash, save. |
| `UserRepository` | DB se baat. Method name se SQL khud banta hai (`existsByEmail`). |
| `Users` | `users` table ki ek row ka Java object. |
| `Role` | `USER` / `ADMIN`. DB ke CHECK rule se match hona zaroori. |
| `SignupRequest` | Client se aane wala data + validation rules. |
| `UserResponse` | Client ko jaane wala data (password hash **nahi**). |
| `PasswordConfig` | BCrypt hasher ka bean. |
| `SecurityConfig` | Kaunse URL khule, kaunse token maangte hain. |
| `RsaKeyProperties` | yml se `.pem` keys padh ke Java key object banata hai. |
| `JwtConfig` | Token **sign** karne wali (encoder) aur **check** karne wali (decoder) machine. |
| `GlobalExceptionHandler` | Saare errors ko clean JSON (ProblemDetail) mein badalta hai. |

---

## 3. Signup flow – step by step

Example request:
```json
POST http://localhost:8081/api/users/signup
{ "email": "akash@test.com", "password": "secret123", "fullName": "Akash" }
```

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant F as Security Filter
    participant UC as UserController
    participant V as @Valid
    participant S as UserService
    participant R as UserRepository
    participant DB as Postgres (users)

    C->>F: POST /api/users/signup
    F->>F: URL public hai? (permitAll) ✅
    F->>UC: request aage bhejo
    UC->>V: SignupRequest check karo
    alt galat input
        V-->>C: 400 + field errors
    end
    UC->>S: signup(request)
    S->>S: email.trim()
    S->>R: existsByEmail(email)
    R->>DB: SELECT ... WHERE email = ?
    alt email pehle se hai
        S-->>C: 409 Email already exists
    end
    S->>S: BCrypt hash(password)
    S->>R: save(new Users(...))
    R->>DB: INSERT INTO users ...
    S-->>UC: UserResponse
    UC-->>C: 201 Created + Location header
```

**Simple words mein:**
1. Security dekhti hai – signup khula URL hai, to aage jaane do.
2. `@Valid` rules check – email sahi format, password 8–72 chars.
3. Email ke spaces hatao (`trim`). Case ki tension nahi – column `citext` hai.
4. Email pehle se hai? → **409**.
5. Password ka BCrypt hash banao (asli password kabhi DB mein nahi).
6. Save karo → `UserResponse` banao → **201 Created**.

### Kaun sa data kahan save hota hai (DB)

Table: **`user_db.public.users`**

| Column | Kahan se aata hai | Example |
|---|---|---|
| `id` | Hibernate UUID banata hai | `7fadf465-...` |
| `email` | request (trimmed) | `akash@test.com` |
| `password_hash` | BCrypt | `$2a$10$N9qo8...` |
| `full_name` | request (trimmed) | `Akash` |
| `role` | default `USER` | `USER` |
| `is_active` | default `true` | `true` |
| `created_at` / `updated_at` | `@PrePersist` | `2026-12-26 08:52:08+00` |

---

## 4. Errors – kab kaunsa status

```mermaid
flowchart TD
    A[Signup request] --> B{Input valid?}
    B -- No --> E400[400 Invalid request<br/>errors: field -> message]
    B -- Yes --> C{existsByEmail?}
    C -- Yes --> E409a[409 Email already exists]
    C -- No --> D[save]
    D --> F{DB UNIQUE fail?<br/>race condition}
    F -- Yes --> E409b[409 Duplicate data]
    F -- No --> OK[201 Created]
```

**Race condition example:** do log ek hi second mein same email se signup karte hain. Dono ko `existsByEmail = false` milta hai. Pehla save ho jata hai, doosre ko DB ka `uk_users_email` rok deta hai → `DataIntegrityViolationException` → humara handler **409** deta hai. Isliye DB rule hi asli guarantee hai, Java check sirf friendly message ke liye.

---

## 5. Security – har request kaise check hoti hai

```mermaid
flowchart TD
    R[Request aayi] --> P{URL public hai?<br/>signup, /api/auth/**,<br/>/actuator/health, /error}
    P -- Haan --> CTRL[Controller]
    P -- Nahi --> T{Authorization: Bearer token hai?}
    T -- Nahi --> E401[401 Unauthorized]
    T -- Haan --> V{JwtDecoder check<br/>signature + expiry}
    V -- Galat / expire --> E401
    V -- Sahi --> CTRL
```

| Setting | Kyun |
|---|---|
| CSRF off | CSRF cookie wale login ka khatra hai. Hum token header mein bhejte hain. |
| STATELESS | Server session (JSESSIONID) nahi rakhta. Har request apna token laati hai → kai servers par scale easy. |
| formLogin / httpBasic off | Browser ka login page / popup nahi chahiye, ye REST API hai. |
| `/error` permitAll | Warna asli 500 error bhi 401 dikhta, debugging mushkil. |

**401 vs 403:** 401 = "tum kaun ho, pata nahi" (token nahi/galat). 403 = "pata hai tum kaun ho, par permission nahi" (USER ne ADMIN wala URL maanga).

---

## 6. JWT + RSA keys – mohar wala example 🔏

Real life example: **Govt office ki mohar (stamp)**
- Mohar sirf ek officer ke paas hai (= **private key**, sirf user-service ke paas).
- Mohar ka design sab ko pata hai, to koi bhi check kar sakta hai ki asli hai ya nakli (= **public key**, baaki services ke paas).
- Nakli banda mohar ka design dekh ke asli mohar nahi bana sakta.

```mermaid
flowchart LR
    subgraph US[user-service]
        PK[private.pem] --> ENC[JwtEncoder<br/>SIGN]
        PUB1[public.pem] --> DEC1[JwtDecoder<br/>VERIFY]
    end
    subgraph OS[vehicle-service / gateway<br/>baad mein]
        PUB2[public.pem] --> DEC2[JwtDecoder<br/>VERIFY]
    end
    ENC -->|token| Client((Client))
    Client -->|Bearer token| DEC1
    Client -->|Bearer token| DEC2
```

**Keys kaise load hoti hain:**

```mermaid
flowchart LR
    Y["application.yml<br/>jwt.public-key: file:./keys/public.pem<br/>jwt.private-key: file:./keys/private.pem"] --> RK[RsaKeyProperties<br/>record]
    RK --> JC[JwtConfig]
    JC --> E[JwtEncoder bean]
    JC --> D[JwtDecoder bean]
    D --> SC[SecurityConfig<br/>oauth2ResourceServer.jwt]
```

1. `@ConfigurationPropertiesScan` (main class) → `RsaKeyProperties` dhoondhta hai.
2. Spring `.pem` file padh ke `RSAPublicKey` / `RSAPrivateKey` bana deta hai.
3. `JwtConfig` dono keys se encoder + decoder banata hai.
4. `SecurityConfig` decoder use karke har Bearer token check karta hai.

⚠️ `keys/` folder `.gitignore` mein hai. **Kabhi commit mat karna.** Naye laptop par keys dobara generate karni padti hain.

**Token andar se kaisa dikhega (Step 4.4 ke baad):**
```json
Header:  { "alg": "RS256", "kid": "cst-key-1" }
Payload: { "sub": "7fadf465-...", "email": "akash@test.com", "roles": ["USER"],
           "iat": 1767000000, "exp": 1767000900 }
Signature: private key se bana hua
```

---

## 7. App start hone par kya hota hai

```mermaid
flowchart TD
    A[mvn spring-boot:run] --> B[Spring beans banata hai]
    B --> C[RsaKeyProperties: .pem keys load]
    C --> D[Flyway: naye V*.sql chalata hai]
    D --> E[Hibernate validate:<br/>entity == table?]
    E --> F[Tomcat port 8081 ready ✅]
    D -. checksum mismatch .-> X[App fail ❌]
    E -. mismatch .-> X
```

⚠️ **Flyway rule:** jo migration (jaise `V1__create_users_table.sql`) ek baar chal chuki hai, usko **kabhi edit mat karo** – comment bhi nahi. Flyway file ka checksum yaad rakhta hai, change hua to app start nahi hogi. Change chahiye to nayi file banao: `V2__...sql`.
(Isliye V1 ke comments abhi bhi purane hain – jaan-boojh kar.)

---

## 8. Local setup (Docker)

```mermaid
flowchart LR
    L[Laptop] -->|localhost:15432| PG[(cst-postgres<br/>container 5432)]
    L -->|localhost:9092| K[cst-kafka]
    L -->|localhost:8090| UI[kafka-ui]
    K <-->|kafka:29092<br/>Docker ke andar| UI
```

- Port `HOST:CONTAINER` → `15432:5432`. 5432 laptop ka Postgres le chuka hai, 5433 office ka SSH tunnel, isliye 15432.
- `init.sql` sirf **pehli baar** (khaali volume) chalti hai aur har service ka alag DB banati hai (database per service).
- `docker compose down` = data rahega, `docker compose down -v` = data bhi delete.

---

## 9. Abhi status aur aage kya

```mermaid
flowchart LR
    S1[4.1 Signup ✅] --> S2[4.2 JWT keys +<br/>Resource server ✅ code]
    S2 --> S3[4.3 UserDetailsService +<br/>AuthenticationManager]
    S3 --> S4[4.4 POST /api/auth/login<br/>token dena]
    S4 --> S5[4.5 GET /api/users/me]
    S5 --> GW[API Gateway]
```

**4.2 checkpoint test (Postman):**
| Request | Expected |
|---|---|
| `POST /api/users/signup` (naya email) | **201** |
| `GET /api/users/abc` (bina token) | **401** |

**Aage (4.4 login) ka plan:** email se user dhoondho → BCrypt `matches()` → token banao (sub = userId, email, roles, 15 min expiry). Galat email **ya** galat password, dono par same **401** – taaki attacker ko pata na chale ki email exist karta hai.
