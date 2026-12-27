# Security Notes – User Service (Hinglish)

> Ye file Spring Security ko **step by step** samjhati hai, usi order mein jismein humne banaya.
> Har topic ka same dhaancha hai: **Real-life example → English definition (interview ke liye) → Project mein kahan → Interview Q&A**.
> Sabse zaroori rule (confusion yahin hota hai): **Login** aur **har request ka check** do ALAG kaam hain. Section 1 pehle padho.

---

## Index

| # | Topic | Status |
|---|---|---|
| 0 | Spring Security kyun chahiye + humare decisions | ✅ |
| 1 | Login vs Har request (Authentication vs Authorization) | ✅ |
| 2 | Dependencies | ✅ |
| 3 | JWT support: keys, RsaKeyProperties, JwtConfig | ✅ |
| 4 | SecurityFilterChain (5 steps, CSRF module bhi) | ✅ |
| 5 | AppUserDetailsService + loadUserByUsername | ✅ |
| 6 | AuthenticationManager bean | ✅ |
| 7 | Login API (4.4), /me (4.5), Refresh token | ⏳ baaki |
| 8 | Final summary + interview cheat sheet | ✅ (jitna bana) |

---

## 0. Spring Security kyun chahiye? Humne kya decide kiya?

**Real-life example:** Society ka gate. Bina guard ke koi bhi andar aa sakta hai. Guard 2 kaam karta hai:
1. Naye resident ko pehchaan ke ID card deta hai (= **login**)
2. Har baar gate par ID card dekhta hai (= **har request ka check**)

**English definition:**
> "Spring Security is a framework that handles **authentication** (who are you?) and **authorization** (what are you allowed to do?) for a Spring application. It works as a chain of filters that every HTTP request passes through before it reaches the controller."

**Humare decisions (aur kyun):**

| Decision | Kyun | Alternative jo nahi liya |
|---|---|---|
| **Bearer token (JWT)** | Microservices: har service khud token check kar sake, bina session share kiye | Session + cookie (sab servers ko session share karna padta) |
| **Stateless** | Server kisi ko yaad nahi rakhta → scale easy | Stateful session |
| **RS256 (2 keys)** | Private key sirf user-service ke paas (token banati hai), baaki services ke paas sirf public key (sirf check) | HS256 (1 secret, sabko dena padta, leak = koi bhi token bana le) |
| **BCrypt** password hash | One-way, slow by design, salt built-in | Plain text / MD5 (kabhi nahi) |
| **Email = login id** | Already unique, password reset ke liye chahiye hi | Alag username (duplicate ka jhanjhat) |

---

## 1. ⭐ Login vs Har request – sabse important

Do bilkul alag flows hain. **Password sirf login par match hota hai. Token sirf baaki requests par check hota hai.** Kabhi bhi dono ek saath nahi.

```mermaid
flowchart LR
    subgraph A["FLOW A: Login (ek baar)"]
        A1[POST /api/auth/login<br/>email + password] --> A2[AuthenticationManager]
        A2 --> A3[loadUserByUsername<br/>DB se user]
        A3 --> A4{BCrypt: password<br/>== hash?}
        A4 -- haan --> A5[JwtEncoder<br/>PRIVATE key se token]
        A4 -- nahi --> A6[401]
    end
    subgraph B["FLOW B: Har doosri request"]
        B1[GET /api/users/me<br/>Authorization: Bearer token] --> B2[Filter chain]
        B2 --> B3{JwtDecoder: signature<br/>+ expiry sahi?<br/>PUBLIC key}
        B3 -- haan --> B4[Controller]
        B3 -- nahi --> B5[401]
    end
```

**Diagram kaise padhein:**
- **Flow A (upar)**: sirf login par chalta hai. Yahan **password** check hota hai, DB khulta hai, aur end mein **naya token banta hai**. Koi purana token yahan dekha hi nahi jaata.
- **Flow B (neeche)**: login ke baad har API call par chalta hai. Yahan **na password, na DB** – sirf token ki mohar (signature) aur expiry check hoti hai.

| | Flow A: Login | Flow B: Har request |
|---|---|---|
| Kab | Ek baar (ya token khatam hone par) | Har API call par |
| Kya check hota hai | **Password** vs BCrypt hash | **Token** ka signature + expiry |
| Kaun karta hai | AuthenticationManager | Filter chain (BearerTokenAuthenticationFilter + JwtDecoder) |
| DB khulta hai? | Haan (user laane ke liye) | Nahi |
| Key | Private key (token **banane**) | Public key (token **check**) |
| Result | Naya token | Request controller tak jaati hai |

**Authentication vs Authorization:**
- **Authentication** = "Tum kaun ho?" → login par password se, phir har request par token se.
- **Authorization** = "Tumhe ye karne ki permission hai?" → role (USER / ADMIN) dekh ke. Example: admin wali API sirf ADMIN ke liye.
- Galat token → **401** (pehchaan nahi). Sahi token par permission nahi → **403**.

---

## 2. Dependencies (pom.xml)

| Dependency | Kya deta hai |
|---|---|
| `spring-boot-starter-security` | Filter chain, `UserDetailsService`, `AuthenticationManager`, `PasswordEncoder` – poora Spring Security |
| `spring-boot-starter-oauth2-resource-server` | JWT support: `JwtEncoder` / `JwtDecoder` (Nimbus library), aur wo filter jo `Authorization: Bearer ...` header padhta hai |

> "OAuth2" naam se confuse mat hona. Hum OAuth2 login (Google se login) nahi kar rahe. Ye dependency sirf **"main JWT tokens check karunga"** wala hissa deti hai. Isi ko "resource server" kehte hain.

---

## 3. JWT support: keys → RsaKeyProperties → JwtConfig

**Real-life example:** Govt office ki mohar. Mohar (private key) sirf ek officer ke paas. Mohar ka design (public key) sabko pata, to koi bhi check kar sakta hai asli hai ya nakli.

```mermaid
flowchart LR
    K[keys/private.pem<br/>keys/public.pem] --> Y[application.yml<br/>jwt.public-key / private-key]
    Y --> R[RsaKeyProperties<br/>.pem → Java key]
    R --> J[JwtConfig]
    J --> E[JwtEncoder<br/>SIGN - login par]
    J --> D[JwtDecoder<br/>VERIFY - har request]
```

| File | Kaam |
|---|---|
| `keys/private.pem` | Token sign karne wali key. **Git mein kabhi nahi** (.gitignore) |
| `keys/public.pem` | Token check karne wali key. Baaki services ko yahi milegi |
| `keys/keypair.pem` | Beech ki file (purana format). App use nahi karta, delete bhi kar sakte ho |
| `RsaKeyProperties` | yml ka path padh ke `.pem` ko `RSAPublicKey` / `RSAPrivateKey` object banata hai |
| `@ConfigurationPropertiesScan` | Main class par. Spring ko `RsaKeyProperties` dhoondhne ko bolta hai |
| `JwtConfig.jwtEncoder()` | Private key se token **banane** wali machine (Flow A) |
| `JwtConfig.jwtDecoder()` | Public key se token **check** karne wali machine (Flow B) |

**English definition (JWT):**
> "A JWT is a signed token with three parts: header, payload (claims like user id, roles, expiry) and signature. With RS256 the server signs it using a private key, and anyone with the public key can verify it was not changed."

---

## 4. SecurityFilterChain – har request ke rules (5 steps)

Har request controller tak pahunchne se pehle is chain se guzarti hai. Spring andar 15+ filters chalata hai; humari 5 lines decide karti hain kaun chalu rahe aur kaise.

```mermaid
flowchart TD
    R[Request] --> S1[1. CSRF off]
    S1 --> S2[2. Stateless - no session]
    S2 --> S3[3. Form login + Basic off]
    S3 --> S4{4. URL public hai?}
    S4 -- haan --> C[Controller]
    S4 -- nahi --> S5{5. JWT valid?}
    S5 -- haan --> C
    S5 -- nahi --> X[401]
```

### Step 1: CSRF (⭐ interview topic – poora module)

**Real-life example:** Cookie = ghar ki chaabi jo hamesha tumhari jeb mein rehti hai. CSRF mein chor tumhe behla ke **tumhari hi jeb wali chaabi** se tumhara darwaza khulwa leta hai, aur tumhe pata bhi nahi chalta.
Humare app mein aisi koi chaabi jeb mein apne aap nahi rehti. Token har baar haath se dena padta hai. To chor darwaza khulwa hi nahi sakta.

**Technical example:**
1. Tum `bank.com` par login ho. Browser ke paas bank ki cookie hai.
2. Doosre tab mein `evil.com` khola. Usmein chhupa form hai jo `bank.com/transfer` par POST karta hai.
3. Browser us request ke saath bank ki cookie **apne aap** jod deta hai.
4. Bank ko lagta hai request tumne bheji → paise gaye.

**English definition (bolne ke liye):**
> "CSRF stands for Cross-Site Request Forgery. It's an attack where a malicious website tricks a logged-in user's browser into sending an unwanted request to our server. Since the browser automatically attaches the session cookie, the server thinks the request is genuine. To prevent it, the server sends a CSRF token with each form, which the attacker's site cannot read. In my project I disabled it, because I use stateless JWT in the Authorization header, and the browser never sends that automatically."

**Kab ON, kab OFF – sirf ek sawaal poochho: "Kya browser login ki jaankari apne aap bhejta hai?"**

| Auth type | Browser apne aap bhejta hai? | CSRF |
|---|---|---|
| Session cookie (JSESSIONID), JSP/Thymeleaf apps | Haan | **ON** |
| Basic / Digest / NTLM (browser mein) | Haan (browser password yaad rakhta hai) | **ON** |
| Bearer token / JWT (humara) | Nahi, code header mein daalta hai | **OFF** |
| API key, OAuth2 token, AWS signature | Nahi | **OFF** |

**Project mein:** `.csrf(csrf -> csrf.disable())`

**Interview Q&A:**
- **Q: CSRF disable kiya, khatarnak nahi?** → "Nahi, kyunki attack cookie par depend karta hai. Main token Authorization header mein bhejta hoon, browser use apne aap kabhi attach nahi karta."
- **Q: Agar token cookie mein rakhte to?** → "Tab CSRF wapas ON karna padta (ya SameSite cookie), kyunki cookie browser apne aap bhejta hai."

### Step 2: Stateless

**Real-life example:** Stateful = hotel ka register, har aane wale ka naam likha hai. Stateless = koi register nahi, har baar apna ID card dikhao.

**English definition:**
> "Stateless means the server does not store any session for the user. Every request carries its own proof of identity, the token, and the server verifies it each time."

**Kyun:** JWT mein pehle se likha hai tum kaun ho. Aur kal 3 servers / 5 services honge – koi bhi request kahin bhi jaaye, sirf public key se check ho jaayegi. Session hota to sab ko session share karna padta (Redis).
Ye line na likho to Spring chupchaap session bana ke `JSESSIONID` cookie bhej deta hai.

**Project mein:** `.sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))`

**Interview Q&A:**
- **Q: Stateful vs stateless? Tumne stateless kyun?** → "JWT use karta hoon, server kisi ko yaad nahi rakhta. Isse koi bhi instance koi bhi request handle kar sakta hai, horizontal scaling easy. Cookie nahi hai, isliye CSRF bhi off kar paya."
- **Q: Nuksaan?** → "Token beech mein cancel karna mushkil. Isliye access token chhota (15 min) aur refresh token DB mein, taaki logout par mita sakun."
- **Q: JWT stateless hai to logout kaise?** → (sabse zyada poocha jaata hai) Upar wala jawab + "zaroori ho to Redis blacklist mein token id daal do".

> **CSRF aur Stateless jude hain:** session nahi → cookie nahi → CSRF ka khatra nahi.

### Step 3: Form login + HTTP Basic off

Spring ke do built-in login tareeke band. **Andar aane ka sirf ek raasta: login API se token, phir har request mein wahi token.**

| Line | Kya hai | Kyun band |
|---|---|---|
| `.formLogin(form -> form.disable())` | Spring ka apna bana hua **HTML login page** + session cookie wala login | Hum REST API bana rahe hain, jo JSON se login karti hai aur token deti hai. Na wo page chahiye, na session |
| `.httpBasic(basic -> basic.disable())` | **Har request ke saath username + password bhejna** (header mein, Base64 mein, jise koi bhi wapas padh sakta hai). Browser iske liye chhota popup dikhata hai; Postman ka "Basic Auth" yahi hai | Hum har baar password nahi bhejte, **bas token bhejte hain**. Token chori ho to 15 min mein bekaar; password chori ho to hamesha ke liye |

```mermaid
flowchart LR
    subgraph Band["❌ Band kiye"]
        F[formLogin<br/>HTML page + session]
        H[httpBasic<br/>har request mein password]
    end
    subgraph Khula["✅ Sirf ye raasta"]
        L[POST /api/auth/login] --> T[Token]
        T --> R[Har request:<br/>Bearer token]
    end
```

**Token bhejne ke baad backend kya karta hai (Flow B):** token ki mohar (signature) public key se check, expiry date/time check, user info padhi. Sab sahi → request aage controller tak. Kuch galat → 401, aage nahi jaati.

> Note: jab hum apna `SecurityFilterChain` bean banate hain, Spring ye dono apne aap chalu nahi karta. Ye do lines **pakka karne ke liye** hain, taaki koi galti se chalu na kar de.

**English (interview):**
> "I disabled formLogin because it's Spring's HTML login page with a session, and my API logs in with JSON and returns a JWT. I disabled httpBasic because it sends the username and password on every request, only Base64-encoded; I want the password sent once at login and only the token after that."

### Step 4: URL rules

| Rule | Kyun khula hai |
|---|---|
| `POST /api/users/signup` | Naya user ke paas token kahan se aayega? |
| `/api/auth/**` | Login (aur baad mein refresh). `**` = iske neeche ka koi bhi path |
| `/actuator/health` | Deploy ke baad **load balancer** har kuch second mein poochta hai "zinda ho?". Uske paas token nahi hota. Isme sirf UP/DOWN dikhta hai, koi secret nahi |
| `/error` | Koi bhi error (jaise 400) aaye to Spring andar hi andar request `/error` par bhejta hai jawab banane ke liye. Ye band ho to asli 400 ki jagah 401 dikhega |
| `anyRequest().authenticated()` | **Baaki sab ke liye token zaroori** |

**`/error` ke baare mein extra:**
- Spring Boot ka apna `BasicErrorController` pehle se `/error` par baitha hai (dikhta nahi).
- Tumne bhi apne controller mein `/error` mapping daali → app start par **"Ambiguous mapping"** error (ek raaste ke do maalik).
- Apna error page chahiye → `ErrorController` interface implement karo (Spring apna wala hata leta hai), ya `server.error.path` se raasta badlo.
- Khatra: `/error` permitAll hai, us par jo API daaloge wo bina token ke sabke liye khuli hogi.

**Ambiguous mapping kab aata hai:** jab **HTTP method + poora path** dono same hon. Same path par ek GET aur ek POST ho → koi dikkat nahi. Compile hamesha ho jaata hai; error **run** karte waqt aata hai.

### Step 5: JWT check

`.oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()))`

Har protected request par: header se `Bearer <token>` nikalo → `JwtDecoder` (public key) se signature + expiry check → sahi to controller, warna **401**. Ye **Flow B** hai.

---

## 5. AppUserDetailsService – "clerk" jo user ka card laata hai

**Real-life example (gym):** Tum counter par gaye. Clerk register se tumhara membership card nikaalta hai. Card par likha hai:
- secret code (= password hash) → manager isse tumhara bola code milata hai
- plan normal / VIP (= role) → VIP ko hi steam room
- membership chalu / band (= disabled) → band hai to code sahi hone par bhi andar nahi

Clerk **sirf card laata hai**, code khud nahi milata.

**English definition:**
> "UserDetailsService is a Spring Security interface with one method, loadUserByUsername. Spring calls it during login to load the user's details – password hash, roles and account status – from wherever users are stored. It does not check the password itself."

**Kahan se aata hai:** Spring Security ka interface (`spring-security-core`, starter ke saath). Spring ne khaali dhaancha diya, DB se laana hum bharte hain.

**Kab call hota hai:** Hum khud kabhi call nahi karte. Login par: Login API → AuthenticationManager → DaoAuthenticationProvider → **loadUserByUsername**. (Console line: `Global AuthenticationManager configured with UserDetailsService bean with name appUserDetailsService`)

**Parameter `username` par email kyun?** Spring har app ke liye bana hai – koi username se login karta hai, koi phone se, hum email se. "username" = "jisse user login karta hai". Humare app mein wo email hai, isliye `findByEmail`.

**Line by line:**
```java
return userRepository.findByEmail(username.trim())   // Step 1: DB se user (Optional<Users>)
        .map(user -> User.withUsername(user.getEmail())  // Step 2: Users → Spring ka card
                .password(user.getPasswordHash())        //   card par BCrypt hash
                .roles(user.getRole().name())            //   USER → "ROLE_USER"
                .disabled(!user.isActive())              //   is_active=false → card par "band" ka nishaan
                .build())
        .orElseThrow(() -> new UsernameNotFoundException("User not found")); // Step 3: na mile to error
```

| Part | Matlab |
|---|---|
| `.map(...)` | **Translation**. DB ka `Users` object Spring nahi samajhta, use `UserDetails` card chahiye. Map badal deta hai. User mila hi nahi to map chalta hi nahi |
| `.password(hash)` | Card par DB wala hash. Manager baad mein typed password isi se milata hai |
| `.roles(...)` | Card par role. Aage authorization isi se (admin APIs) |
| `.disabled(...)` | **Check nahi karta**, sirf nishaan lagata hai. Check manager karta hai |
| `.build()` | Card ready → manager ko |
| `orElseThrow` | Message generic (email logs mein nahi). Spring ise BadCredentials mein badal deta hai, client ko same error |

**Galtiyan jo hui thi (yaad rakhna):**
- `(UserDetails)` cast kiya tha → compile ho jaata, login par **ClassCastException**. Cast nahi, naya object **banao**.
- `Users` entity se hi `UserDetails` implement nahi karwaya → entity DB ka kaam, UserDetails security ka (**separation of concerns**).

---

## 6. AuthenticationManager – "manager" jo password milata hai

```mermaid
flowchart LR
    L[Login API] --> M[AuthenticationManager<br/>ProviderManager]
    M --> P[DaoAuthenticationProvider]
    P --> U[AppUserDetailsService<br/>card laao]
    P --> B[PasswordEncoder<br/>BCrypt match]
```

**Diagram:** Login API sirf manager se baat karti hai. Manager andar `DaoAuthenticationProvider` ko kaam deta hai, jo clerk (card laao) aur BCrypt (password milao) dono ko jodta hai.

**English definition:**
> "AuthenticationManager is the entry point for login in Spring Security. It takes the user's credentials and asks its providers to authenticate them. DaoAuthenticationProvider loads the user through UserDetailsService and checks the password with the PasswordEncoder."

**Line by line:**
```java
DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService); // Step 1: worker + clerk
provider.setPasswordEncoder(passwordEncoder);   // Step 2: BCrypt se password check
return new ProviderManager(provider);           // Step 3: worker ko manager mein lapeto
```

| Cheez | Matlab |
|---|---|
| **Dao** | Data Access Object – user DB se aayega, humari service ke through |
| `setPasswordEncoder` | **Strategy pattern**: kal Argon2 chahiye to sirf ye line badlegi |
| `ProviderManager` | Kai providers rakh sakta hai (DB login + kal Google login), ek-ek karke try karta hai |
| Arguments | Spring khud deta hai: `AppUserDetailsService` (@Service) aur BCrypt bean (`PasswordConfig`) |

**Manager ke 3 check:** (1) user mila? (2) password == hash? (3) account band to nahi? Teeno sahi → pass. Koi bhi galat → exception → 401.

---

## 7. Aage kya (⏳ baaki)

| Step | Kya | Flow |
|---|---|---|
| 4.4 | `POST /api/auth/login` → manager se check → JwtEncoder se 15 min token. Galat email ya password, dono par same: "Invalid email or password" (taaki pata na chale kaunsa email exist karta hai) | A |
| 4.5 | `GET /api/users/me` → token se userId → profile | B |
| Next | Refresh token (DB table, rotation, logout) | A ka hissa |

**Token ke baare mein clear:**
- Signup par token **nahi** milta, sirf user banta hai.
- Login par purana token dekha hi nahi jaata. Password sahi → **naya** token. Purana apni expiry tak chalta rahega.
- Access token humare DB mein **store nahi** hota, sirf user ke paas hota hai.
- Refresh token: user 1 baar login kare, 7 din password na daale. 15 min par app chupchaap naya access token le leta hai. Token request ke **shuru** mein check hota hai, to lamba upload beech mein expire hone par bhi poora hota hai.

---

## 8. Final summary (ab tak)

1. **Login (Flow A)** = password check, DB khulta hai, private key se **naya token**. Kaun: AuthenticationManager → DaoAuthenticationProvider → AppUserDetailsService + BCrypt.
2. **Har request (Flow B)** = sirf token check, public key se, DB nahi. Kaun: filter chain + JwtDecoder.
3. **Filter chain** 5 steps: CSRF off → stateless → form/basic off → URL rules → JWT check.
4. **CSRF off** kyunki browser token apne aap nahi bhejta. **Stateless** kyunki JWT + microservices scaling.
5. `/actuator/health` load balancer ke liye, `/error` Spring ke error jawab ke liye khula.
6. **RS256**: private key sirf user-service (banane), public key sab (check).

### Interview cheat sheet

| Sawaal | Ek line jawab |
|---|---|
| Authentication vs Authorization? | Kaun ho (login/token) vs kya kar sakte ho (role) |
| 401 vs 403? | Pehchaan nahi vs permission nahi |
| CSRF kyun off? | Token header mein, browser apne aap nahi bhejta |
| Stateless kyun? | JWT mein identity hai, koi bhi instance check kar sake, scaling easy |
| JWT logout kaise? | Chhota access token + DB mein refresh token mitao (zaroori ho to Redis blacklist) |
| RS256 vs HS256? | RS256: sirf ek service token bana sakti hai, baaki sirf check. HS256: secret sabko dena padta |
| UserDetailsService kya karta hai? | Login par DB se user ka card laata hai, password khud nahi milata |
| AuthenticationManager kya karta hai? | Card par password (BCrypt) aur account status check karta hai |
| Email se login kyun? | Unique hai, reset ke liye chahiye hi; low-literacy users ke liye asli jawab phone + OTP |
