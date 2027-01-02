# Feature 1: Refresh Token (Hinglish)

> Service: **user-service** · Status: ⏳ design final, code baaki
> Pehle padho: [../security-notes.md](../security-notes.md) (Flow A login vs Flow B har request)

---

## 1. Problem: kyun chahiye?

Access token sirf **15 minute** chalta hai (chhota rakha taaki chori ho to jaldi bekaar ho jaaye).
Par agar sirf access token ho, to user ko **har 15 minute mein password** daalna padega. Koi app aise use nahi karega.

**Solution:** login par **do token** do:

| Token | Umar | Kaam | Kahan jaata hai |
|---|---|---|---|
| **Access token** (JWT) | 15 min | Har API kholna | Har request ke header mein: `Authorization: Bearer ...` |
| **Refresh token** (random string) | 7 din | Sirf naya access token lena | Sirf `POST /api/auth/refresh` par |

---

## 2. Real-life example: Hotel 🏨

- Check-in par **passport** dikhaya (= email + password) → 2 cheezein mili:
  - **Room key card** – 1 din chalta hai, har darwaze par dikhana padta hai (= **access token**)
  - **Booking slip** – 7 din valid; key card expire ho to reception par dikhao, **naya card mil jaata hai, passport dobara nahi maangte** (= **refresh token**)
- Key card har jagah dikhta hai → chori ka chance zyada → jaldi expire.
- Booking slip sirf reception par → zyada din chal sakti hai.

---

## 3. Kaun si API, kaun call karta hai?

| API | Kaun call karta hai | Kab |
|---|---|---|
| `POST /api/auth/login` | **User** (login button) | Pehli baar, ya jab refresh token bhi expire ho jaaye |
| `GET /api/users/me` aur baaki APIs | **UI** (screens ke liye) | Har waqt, access token ke saath |
| `POST /api/auth/refresh` | **UI apne aap** (interceptor code) – user ko pata bhi nahi chalta | Jab koi API **401** de (access token expire) |
| `POST /api/auth/logout` | **User** (logout button) | Jab chahe |

> Backend khud kabhi kuch call nahi karta, koi scheduler nahi. Refresh hamesha **UI** bhejta hai.

---

## 4. Flows

### 4.1 Login (ab 2 token milenge)

```mermaid
sequenceDiagram
    autonumber
    participant UI
    participant API as user-service
    participant DB as Postgres
    UI->>API: POST /api/auth/login {email, password}
    API->>API: AuthenticationManager: BCrypt password check
    API->>API: JwtService: access token (15 min)
    API->>API: refresh token = random 32 bytes
    API->>DB: INSERT refresh_tokens (user_id, SHA-256 hash, expires_at = now+7d)
    API-->>UI: 200 {accessToken, refreshToken, expiresIn: 900}
```

**Note:** DB mein **asli refresh token nahi**, sirf uska **hash** jaata hai. Asli token sirf UI ke paas.

### 4.2 Refresh (UI apne aap karta hai)

```mermaid
sequenceDiagram
    autonumber
    participant UI
    participant API as user-service
    participant DB as Postgres
    UI->>API: GET /api/users/me (purana access token)
    API-->>UI: 401 (expired)
    UI->>API: POST /api/auth/refresh {refreshToken}
    API->>DB: token ka hash dhundho
    alt mila + revoked nahi + expired nahi + user active
        API->>DB: purana token revoke (revoked_at = now)
        API->>DB: naya refresh token INSERT (phir 7 din)
        API->>API: naya access token (role DB se dobara padha)
        API-->>UI: 200 {naya accessToken, naya refreshToken}
        UI->>API: GET /api/users/me (naya access token) → 200
    else nahi mila / expired
        API-->>UI: 401 → UI login screen dikhata hai
    end
```

### 4.3 Logout

```mermaid
flowchart LR
    A[Logout button] --> B[POST /api/auth/logout<br/>refreshToken]
    B --> C[DB: revoked_at = now]
    C --> D[204 No Content]
    D --> E[UI dono token mita deta hai]
```

> Logout ke baad bhi purana **access token zyada se zyada 15 min** chal sakta hai (wo DB mein nahi hai). Isi liye access token chhota hai.

### 4.4 Rotation aur Reuse detection (simple) 🚨

**Rotation = har refresh par purani parchi phaad do, nayi parchi do.** Har refresh token sirf **ek baar** chalta hai.

```
Login            → R1 mila
15 min baad      → R1 bheja → server: R1 band ❌, R2 diya ✅
15 min baad      → R2 bheja → server: R2 band ❌, R3 diya ✅
...
```

**Reuse detection = band parchi dobara aayi, matlab kisi ne copy ki hai.**

Akash ke app ke paas hamesha sabse **naya** token hota hai. To purana (band) token sirf wahi bhej sakta hai jisne kabhi use **copy** kar liya tha.

| Time | Kya hua | Server kya karta hai |
|---|---|---|
| 10:00 | Chor ne Akash ka **R1** copy kar liya | (server ko pata nahi) |
| 10:15 | Akash ke app ne R1 bheja | R1 band, Akash ko **R2** |
| 10:20 | Chor ne **R1** bheja | 🚨 R1 to pehle hi band hai! Matlab copy hua hai → Akash ke **saare** tokens band (R2 bhi) → 401 |
| 10:30 | Akash ka app R2 bhejta hai | 401 → login screen |
| 10:31 | Akash email + password se login | ✅ naya R, andar. Chor ke paas password nahi → bahar hi rahega |

> Akash ko ek baar dobara login karna pada, par chor hamesha ke liye bahar. Ye sauda theek hai.

**Ulta case:** agar chor ne pehle use kar liya (10:10 par R1 bheja) → chor ko R2 milta hai, Akash ke paas R1 reh jaata hai. 10:15 par Akash R1 bhejta hai → band token aaya → 🚨 saare band → chor ka R2 bhi band. Dono case mein chor bahar.

---

## 5. Scenarios (user ki nazar se)

### Scenario 1: Roz app use, 30 din tak
```
Din 1   login (email+password)   → access (15 min) + refresh (Din 8 tak)
Din 1   har 15 min               → UI chupchaap /refresh → NAYA access + NAYA refresh (phir 7 din)
Din 2…30 app khola               → /refresh → naya jodi, ghadi phir 7 din
Result: ✅ 30 din mein ek baar bhi password nahi
```
Har refresh par naya refresh token → uski 7 din ki ghadi **phir se shuru**. Isko **sliding expiry** kehte hain. (Instagram, Swiggy aise hi.)

### Scenario 2: Din 1 login, phir 30 din app band
```
Din 1     login → refresh token Din 8 tak valid
Din 2–30  koi refresh nahi hua
Din 8     refresh token expire
Din 31    app khola → 401 → /refresh → 401 (expired) → login screen
Result: 🔑 email + password dobara
```

### Scenario 3: Phone chori ho gaya (unlock tha)
Chor app chala sakta hai (yahi long-login ka trade-off hai). Bachaav:
1. Akash kisi aur device se login → **"Log out from all devices"** → server saare refresh tokens band → chor 15 min mein bahar.
2. Password badla → saare purane refresh tokens band.
3. Sensitive kaam (email / password badalna) par **password dobara** maango → chor app chala sakta hai, account cheen nahi sakta.
4. Password yaad nahi → "Forgot password" → email/phone OTP. (Isi liye signup par email zaroori.)

### Scenario 4: Role badla (USER → ADMIN)
Refresh ke waqt role **DB se** padhte hain, purane token se copy nahi. To 15 min ke andar naya access token mein ADMIN aa jaata hai, logout ki zaroorat nahi.
Ulta case (ADMIN → USER) zyada khatarnak: purana token 15 min tak ADMIN bolega. Zaroori ho to us user ke refresh tokens revoke kar do.

---

## 5A. Simple sawaal-jawaab (jo confuse karte hain)

### Q1. Akash ka phone off hai, usne Sanket ke phone par login kiya. Kya hoga?
- Sanket ke phone ke liye **ek nayi row** banti hai (naya refresh token). Akash ke apne phone wali row **waisi hi** rehti hai.
- Dono phone alag-alag, ek saath chalte hain. Ek row = ek device.
- ⚠️ Sanket ke phone par Akash **login hi rahega** (7 din sliding, agar app khulta rahe).
- Isliye Akash ko Sanket ke phone par **logout** karna chahiye → sirf **Sanket wale phone ki row** band hoti hai. Akash ka apna phone login hi rehta hai.
- Bhool gaya? Apne phone se baad mein **"Log out from all devices"** → saari rows band.

```
users: Akash
  └─ refresh_tokens
       ├─ row 1: Akash ka phone   (chalu)
       └─ row 2: Sanket ka phone  (logout karte hi → revoked)
```

### Q2. Table mein entry kab-kab padti hai?
| Kab | Table mein kya hota hai |
|---|---|
| **Login** (har device par) | **1 nayi row** |
| **Refresh** (har baar) | Purani row par `revoked_at` lagta hai + **1 nayi row** (rotation) |
| **Logout** | Us device ki row par `revoked_at` lagta hai (koi nayi row nahi) |
| **Access token** | **Kabhi save nahi hota**. Wo DB mein jaata hi nahi |

Matlab ek user ki **kai rows** hongi (har login + har refresh). Chalu row har device ki sirf **ek** hoti hai, baaki band (revoked) purani rows hain.
Purani rows jama hoti rahengi → baad mein ek **cleanup job** (jaise roz raat ko: 30 din se purani revoked/expired rows delete). ⏸ abhi parked.

### Q3. Logout par user ke saare records delete karenge?
**Nahi.** Do wajah:
1. Logout sirf **us device** ka hota hai. Akash ne Sanket ke phone se logout kiya → uska apna phone band nahi hona chahiye.
2. Row **delete nahi, revoke** karte hain (`revoked_at = now`). Agar delete kar di, to kal wahi purana token dobara aaye to server ko bas "nahi mila" dikhega. Row rahegi to server pehchaan lega "ye band token dobara aaya = chori" (reuse detection).
- "Log out from all devices" = user ki **saari** rows revoke (delete nahi).
- Delete sirf cleanup job karega, jab rows bahut purani ho jaayein.

### Q4. Hash hi kyun? Dikhta kaisa hai? Token store nahi karenge to match kaise hoga?
**Dikhta aisa hai:**
```
Asli refresh token (sirf user ke paas):  kX3p9QmZ_2vL8aT1yHcR0wE5uN7bJ4sD6fG8hK2lM0o
SHA-256 hash (DB mein):                  3f1a9c0e7b52d4a8e6f1c3b09d7e2a45f8c1b6d3e9a0f2c4b7d5e8a1c3f6b9d0
```
**Match aise hota hai:**
```
User bhejta hai: kX3p9QmZ...          (asli token)
Server: SHA-256(kX3p9QmZ...) = 3f1a9c0e...
Server: DB mein "3f1a9c0e..." wali row dhundho → mil gayi ✅
```
SHA-256 ka rule: **same input → hamesha same hash**. Isliye hash karke dhundh sakte hain. Aur hash se **wapas asli token nahi ban sakta** (one-way).

**Kyun:** maan lo DB leak ho gaya (hacker ne table copy kar li). Uske paas sirf hashes hain:
- Hash ko token ki tarah bheje → server use **phir se hash** karega → alag value → 401.
- Hash se asli token nikaal nahi sakta.
To leak hone par bhi koi login nahi kar sakta.

> Real-life: bank tumhari ungli nahi, tumhare **fingerprint ka pattern** rakhta hai. Pattern chori ho jaaye to bhi koi tumhari ungli nahi bana sakta.

(Password ke liye BCrypt kyun aur yahan SHA-256 kyun? BCrypt har baar **alag** hash deta hai (salt), to usse row dhundh nahi sakte. Password chhota aur guess ho sakta hai, isliye slow BCrypt. Refresh token 43 random characters ka hai, guess karna namumkin, isliye fast SHA-256 kaafi hai.)

### Q5. Random string hi kyun, JWT kyun nahi? Usme kya store rehta hai?
**Random string mein kuch bhi store nahi hota.** Ye bas ek **lottery ticket number** jaisa hai. Saari jaankari **DB ki row** mein hai:

| Jaankari | Kahan hai |
|---|---|
| Kis user ka | `user_id` column |
| Kab expire | `expires_at` column |
| Chalu ya band | `revoked_at` column |
| Random string | sirf ek chaabi, jisse row dhundhi jaati hai |

**JWT kyun nahi?** JWT ka fayda ye hai ki server **bina DB ke** check kar le (access token ke liye yahi chahiye). Refresh token ko to hum **DB mein check karte hi hain** (band hua ya nahi, ye sirf DB bata sakta hai). To JWT ka fayda khatam, aur nuksaan bache:
- JWT lamba hota hai aur uske andar ki jaankari (user id, role) koi bhi jwt.io par padh sakta hai.
- Expiry token ke andar likhi ho to badal nahi sakte; DB mein hai to kabhi bhi band kar sakte hain.
- Random string chhoti, kuch nahi batati, aur DB se turant band ho sakti hai.

> Seedha yaad rakho: **Access token = ID card** (jaankari andar likhi, koi bhi check kar le). **Refresh token = locker ki chaabi number** (andar kuch nahi, sab locker/DB mein).

---

## 6. Design decisions (simple)

| # | Sawaal | Humne kya chuna | Ek line mein kyun |
|---|---|---|---|
| 1 | Refresh token kaisa ho? | **Random string** (43 characters) | DB mein check karna hi hai, to JWT ki zaroorat nahi (Q5) |
| 2 | DB mein kya rakhein? | Token ka **SHA-256 hash** | DB leak ho to bhi token bekaar (Q4) |
| 3 | BCrypt kyun nahi? | **SHA-256** | Hash se row dhundhni hai; BCrypt har baar alag hash deta hai (Q4) |
| 4 | Kitne din chale? | **7 din**, har refresh par phir 7 din (**sliding**) | Hafte mein ek baar app kholo to login bana rahe |
| 5 | Har refresh par naya token? | **Haan (rotation)** | Chori hua token sirf ek baar chale (4.4) |
| 6 | Band token dobara aaye to? | **User ke saare tokens band (reuse detection)** | Band token sirf copy karne wala bhej sakta hai = chori (4.4) |
| 7 | Role kahan se? | Refresh par **DB se** dobara padho | Promotion/demotion jaldi lagu ho |
| 8 | Token kaise bhejein? | Abhi **JSON body** mein | Simple; cookie wala tareeka baad mein (Gateway ke time) |
| 9 | Kitne devices? | **Har login = alag row** | Phone + laptop dono login rahein (Q1) |
| 10 | Logout par? | Row **revoke**, delete nahi | Reuse detection ke liye purani row chahiye (Q3) |

---

## 7. Database: `V2__create_refresh_tokens_table.sql`

| Column | Type | Note |
|---|---|---|
| `id` | UUID PK | |
| `user_id` | UUID, FK → `users.id`, **ON DELETE CASCADE** | user delete → uske tokens bhi delete |
| `token_hash` | TEXT, **UNIQUE** | lookup isi se; UNIQUE apne aap index bana deta hai |
| `expires_at` | TIMESTAMPTZ NOT NULL | created + 7 din |
| `revoked_at` | TIMESTAMPTZ NULL | NULL = chalu, date = band |
| `created_at` | TIMESTAMPTZ NOT NULL DEFAULT now() | |

- Index: `user_id` par bhi (query: "is user ke saare tokens band karo").
- Ek row = ek device/login session.

```mermaid
erDiagram
    USERS ||--o{ REFRESH_TOKENS : "has (1 per device)"
    USERS { uuid id PK
            citext email }
    REFRESH_TOKENS { uuid id PK
                     uuid user_id FK
                     text token_hash UK
                     timestamptz expires_at
                     timestamptz revoked_at
                     timestamptz created_at }
```

---

## 8. APIs (final shape)

| API | Body | Success | Fail |
|---|---|---|---|
| `POST /api/auth/login` | `{email, password}` | 200 `{accessToken, refreshToken, tokenType, expiresIn}` | 401 "Invalid email or password" |
| `POST /api/auth/refresh` | `{refreshToken}` | 200 `{accessToken, refreshToken, tokenType, expiresIn}` | 401 (nahi mila / expired / revoked / user band) |
| `POST /api/auth/logout` | `{refreshToken}` | 204 | 204 bhi (token pehle se band ho tab bhi – logout hamesha "ho gaya") |

Teeno `/api/auth/**` ke andar hain → SecurityConfig mein pehle se `permitAll`. Refresh/logout par access token nahi chahiye, **refresh token hi saboot hai**.

---

## 9. Code plan (kya banega)

| File | Kaam | Kaun likhega |
|---|---|---|
| `db/migration/V2__create_refresh_tokens_table.sql` | table + index | Akash |
| `domain/RefreshToken.java` | entity (`isActive()`, `revoke()`) | Akash |
| `repository/RefreshTokenRepository.java` | `findByTokenHash`, revoke-all query | Akash |
| `service/RefreshTokenService.java` | `create(user)`, `rotate(token)`, `revoke(token)`, `revokeAll(userId)`, hashing | saath mein |
| `dto/RefreshRequest.java` | `{refreshToken}` | Akash |
| `dto/TokenResponse.java` | `refreshToken` field jodna | Akash |
| `service/AuthService.java` | login par refresh token bhi banana; `refresh()`, `logout()` | saath mein |
| `web/AuthController.java` | `/refresh`, `/logout` | Akash |
| `exception/GlobalExceptionHandler.java` | `InvalidRefreshTokenException` → 401 | Akash |

**System design concepts jo lag rahe hain:** token rotation · reuse detection · hashing secrets at rest · sliding expiry · revocation (stateless JWT ki kami ka ilaaj) · defense in depth

---

## 10. Edge cases

| Case | Kya hoga |
|---|---|
| Refresh token galat / bana-banaya | DB mein hash nahi mila → 401 |
| Expired refresh token | 401 → login screen |
| Revoked token dobara aaya | 🚨 reuse → user ke saare tokens band → 401 |
| User deactivate (`is_active=false`) ho gaya | Refresh par DB check → 401, naya token nahi |
| User delete ho gaya | `ON DELETE CASCADE` → token row hi nahi → 401 |
| Do tabs ek saath refresh karein | Pehla jeet jaata hai, doosre ko revoked token dikhega → reuse detection trigger ho sakta hai. Abhi accept; UI ek waqt mein ek hi refresh bheje (interceptor mein lock) |
| Purani (expired/revoked) rows jama hoti rahein | Baad mein scheduled cleanup job (ShedLock) – ⏸ parked |

---

## 11. Tests (Postman + baad mein JUnit)

1. Login → `refreshToken` mila, DB mein row hai, `token_hash` asli token se **alag** hai.
2. `/refresh` sahi token → 200, **naya** refreshToken (purane se alag); DB mein purani row `revoked_at` set.
3. Wahi **purana** token dobara `/refresh` → 401, aur user ki **saari** rows revoked (reuse detection).
4. `/logout` → 204; phir us token se `/refresh` → 401.
5. Bana-banaya token `abc` → 401.
6. DB mein `expires_at` ko past mein karke `/refresh` → 401.
7. User ka role DB mein ADMIN karo → `/refresh` → naye access token (jwt.io) mein `roles: ["ADMIN"]`.

---

## 12. Interview Q&A

**Q: Refresh token kyun, jab access token lamba rakh sakte the?**
> "A long access token can't be revoked – it's stateless. So I keep access tokens short (15 min) and use a refresh token that lives in the DB. I can revoke it on logout, password change or 'log out all devices'."

**Q: Refresh token DB mein plain kyun nahi?**
> "I store only a SHA-256 hash. If the DB leaks, the tokens are useless. SHA-256 and not BCrypt, because I need to look the row up by hash, and the token is already 256 bits of randomness."

**Q: Rotation aur reuse detection kya hai?**
> "Every refresh revokes the old token and issues a new one. If a revoked token ever comes back, someone copied it, so I revoke all of that user's refresh tokens."

**Q: Instagram saal bhar password kyun nahi maangta? Safe hai?**
> "Sliding refresh tokens – each use extends the session. It's a UX trade-off. Security comes from server-side revocation and re-authentication for sensitive actions like changing the password or email."

**Q: Logout ke baad access token?**
> "It can still work until it expires – at most 15 minutes. If that's not acceptable, add its `jti` to a Redis blacklist until expiry."

---

## 13. Status

- [x] Concept + design discuss
- [x] V2 migration file (app chala ke check karna baaki)
- [ ] Entity + repository
- [ ] RefreshTokenService (create / rotate / revoke / revokeAll)
- [ ] Login mein refresh token
- [ ] `/refresh` API
- [ ] `/logout` API
- [ ] Postman tests (section 11)
- [ ] Commit + yahan status update
