# 3D Print Showcase & Ordering Platform — Setup Guide

A minimalist, **blueprint/technical-drawing** styled web app where customers can view 3D models (STL/OBJ) to preview what a printed part will look like, browse printing services, place print orders, and where admins manage models/services/orders. Backend is Java Spring Boot; frontend is a static Three.js app.

> **Status: implemented.** The `backend/` and `frontend/` directories in this repo contain the actual working code — this guide doubles as documentation of what was built and as deployment instructions. The backend has been verified to compile and package (`./mvnw package`) successfully. A few snippets below are simplified for explanation; where the real code differs slightly (e.g. the frontend reads its API base URL from `frontend/js/env.js` rather than a hardcoded constant), the code in the repo is authoritative.

## Why not "Spring Boot on Vercel" directly

Vercel's free tier runs **serverless functions** (Node/Python/Go/Ruby) and **static sites** — it does not host a persistent JVM/servlet container. A Spring Boot app needs a long-running process, so it cannot be deployed to Vercel as-is.

**Chosen architecture (split hosting):**

```
┌─────────────────────────┐        HTTPS/JSON        ┌───────────────────────────┐
│  Frontend (Vercel free) │  ───────────────────────▶ │  Backend (Render free)    │
│  Static HTML/CSS/JS     │ ◀─────────────────────── │  Spring Boot REST API     │
│  Three.js STL/OBJ viewer│                            │  Spring Security (JWT)    │
│  Blueprint UI           │                            │  JPA / Hibernate          │
└─────────────────────────┘                            └─────────────┬─────────────┘
                                                                      │
                                                     ┌────────────────▼────────────────┐
                                                     │  Supabase (free)                 │
                                                     │  - Postgres DB (users, orders,   │
                                                     │    services, model metadata)     │
                                                     │  - Storage bucket (STL/OBJ files)│
                                                     └───────────────────────────────────┘
```

- **Vercel** → static frontend only (`frontend/`), free forever.
- **Render** → Spring Boot API (`backend/`), free web service tier (note: sleeps after inactivity, cold start ~30–60s).
- **Supabase** → free Postgres database + free Storage bucket (1GB) for the actual STL/OBJ files, so backend restarts never lose data.

---

## 0. Prerequisites

- Java 21 (or 17) + Maven installed
- Node.js (only needed for the Vercel CLI, not for the app itself — frontend is plain JS)
- A GitHub account (Render and Vercel both deploy from a Git repo)
- Free accounts: [Supabase](https://supabase.com), [Render](https://render.com), [Vercel](https://vercel.com)

Repo layout we'll build:

```
3d-printing/
├── backend/            # Spring Boot project (deployed to Render)
└── frontend/            # Static site (deployed to Vercel)
```

---

## 0.5 Run it locally first — no Supabase/Render/Vercel accounts needed

Before wiring up any external accounts, test the whole app on your machine using the built-in
**`local` Spring profile**. It swaps Supabase Postgres for an embedded H2 file database and
Supabase Storage for local disk — everything else (auth, JWT, order flow, 3D viewer, admin
screens) is the same code path that runs in production.

**1. Build and start the backend on port 8080:**

```bash
cd backend
./mvnw clean package -DskipTests
java -jar target/printshop-0.0.1-SNAPSHOT.jar --spring.profiles.active=local
```

This creates `backend/data/` (H2 db file + uploaded models — gitignored) and, on first run,
seeds an admin account (`admin@example.com` / `admin1234`, from `application-local.properties`)
plus three default services. Leave this terminal running.

**2. In a second terminal, serve the frontend on port 5500** (must be 5500 — it's what
`cors.allowed-origin` in `application-local.properties` allows):

```bash
cd frontend
npx serve -l 5500 .
```

(Or `python -m http.server 5500` from inside `frontend/` — either works. `env.js` is left
commented out for local dev, so the frontend automatically calls `http://localhost:8080/api`.)

**3. Open `http://localhost:5500/index.html` in a browser** and try the golden path:
register a customer → Order Printing → upload an `.stl`/`.obj` file → confirm it renders in the
embedded viewer → pick a service → submit → see it under "Your orders". Then log in as
`admin@example.com` / `admin1234` and check **Admin → Orders** / **Admin → Services**.

To start over with a clean database, stop the backend and delete `backend/data/`.

Once this all works, continue to Steps 1–5 below to move to the real Supabase/Render/Vercel deployment — the only file that changes when you do is `frontend/js/env.js` (uncomment and set your Render URL) plus the env vars in Render's dashboard.

---

## 1. Set up Supabase (database + file storage)

1. Create a new Supabase project (choose a region close to your Render region to reduce latency).
2. Go to **Project Settings → Database** and copy the connection string (use the **connection pooler** URI, port `6543`, for use from Render's free tier).
3. Go to **Storage** → create a new bucket named `models` → set it to **private** (we'll serve files through signed URLs generated by the backend, not public links).
4. Go to **Project Settings → API** and copy:
   - `Project URL`
   - `service_role` key (server-side only — never expose this in the frontend)

You'll plug these into the backend's environment variables in Step 5.

---

## 2. Backend — Spring Boot project

### 2.1 Generate the project

Use [start.spring.io](https://start.spring.io) (or `curl`) with:

- **Project**: Maven
- **Language**: Java 21
- **Dependencies**: Spring Web, Spring Security, Spring Data JPA, PostgreSQL Driver, Validation, Lombok

```bash
curl https://start.spring.io/starter.zip \
  -d dependencies=web,security,data-jpa,postgresql,validation,lombok \
  -d type=maven-project -d javaVersion=21 -d groupId=com.edgeextrude \
  -d artifactId=printshop -d name=printshop \
  -d packageName=com.edgeextrude.printshop -o backend.zip
unzip backend.zip -d backend
```

Also add to `pom.xml` (Supabase Storage speaks the S3 protocol, so use the AWS S3 SDK to talk to it):

```xml
<dependency>
    <groupId>software.amazon.awssdk</groupId>
    <artifactId>s3</artifactId>
    <version>2.25.60</version>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-api</artifactId>
    <version>0.11.5</version>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-impl</artifactId>
    <version>0.11.5</version>
    <scope>runtime</scope>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-jackson</artifactId>
    <version>0.11.5</version>
    <scope>runtime</scope>
</dependency>
```

### 2.2 Package structure

```
com.edgeextrude.printshop
├── config/          # SecurityConfig, CorsConfig, StorageConfig
├── model/           # User, Role, Service3D, PrintOrder, Model3D
├── repository/      # Spring Data JPA repositories
├── security/        # JwtFilter, JwtService, UserDetailsService impl
├── controller/      # AuthController, ModelController, ServiceController, OrderController, AdminController
├── dto/             # Request/response records
└── service/         # business logic + Supabase storage client
```

### 2.3 Domain model

```java
// model/Role.java
public enum Role { ADMIN, CUSTOMER }

// model/User.java
@Entity
@Table(name = "app_user")
@Data
public class User {
    @Id @GeneratedValue private Long id;
    @Column(unique = true, nullable = false) private String email;
    @Column(nullable = false) private String passwordHash;
    private String fullName;
    @Enumerated(EnumType.STRING) private Role role = Role.CUSTOMER;
    private Instant createdAt = Instant.now();
}

// model/Service3D.java  -- a printing service offering, e.g. "FDM PLA Print"
@Entity
@Data
public class Service3D {
    @Id @GeneratedValue private Long id;
    private String name;
    private String description;
    private String material;       // PLA, ABS, PETG, Resin...
    private BigDecimal pricePerGram;
    private BigDecimal baseFee;
    private boolean active = true;
}

// model/Model3D.java  -- an uploaded STL/OBJ file
@Entity
@Data
public class Model3D {
    @Id @GeneratedValue private Long id;
    private String name;
    private String fileFormat;      // stl / obj
    private String storageKey;      // path in Supabase bucket
    private Double estimatedVolumeCm3;
    @ManyToOne private User owner;
    private Instant uploadedAt = Instant.now();
}

// model/PrintOrder.java
@Entity
@Data
public class PrintOrder {
    @Id @GeneratedValue private Long id;
    @ManyToOne private User customer;
    @ManyToOne private Model3D model;
    @ManyToOne private Service3D service;
    private int quantity = 1;
    @Enumerated(EnumType.STRING) private OrderStatus status = OrderStatus.PENDING;
    private BigDecimal quotedPrice;
    private String notes;
    private Instant createdAt = Instant.now();
}

public enum OrderStatus { PENDING, ACCEPTED, PRINTING, COMPLETED, CANCELLED }
```

### 2.4 Security (JWT, role-based)

- `POST /api/auth/register` and `POST /api/auth/login` issue a JWT containing `role`.
- `JwtFilter` reads the `Authorization: Bearer <token>` header on every request and populates the Spring Security context.
- `SecurityConfig` locks down routes by role:

```java
@Bean
SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
    http.csrf(csrf -> csrf.disable())
        .cors(Customizer.withDefaults())
        .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/api/auth/**", "/api/services", "/api/models/*/view").permitAll()
            .requestMatchers("/api/admin/**").hasRole("ADMIN")
            .anyRequest().authenticated())
        .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
    return http.build();
}
```

### 2.5 Supabase Storage integration

Supabase Storage is S3-compatible. Point the AWS SDK's S3 client at Supabase's S3 endpoint (`https://<project-ref>.supabase.co/storage/v1/s3`):

```java
@Configuration
public class StorageConfig {
    @Bean
    S3Client s3Client(@Value("${supabase.s3.endpoint}") String endpoint,
                      @Value("${supabase.s3.access-key}") String accessKey,
                      @Value("${supabase.s3.secret-key}") String secretKey) {
        return S3Client.builder()
            .endpointOverride(URI.create(endpoint))
            .region(Region.of("us-east-1")) // Supabase ignores region but SDK requires one
            .credentialsProvider(StaticCredentialsProvider.create(
                AwsBasicCredentials.create(accessKey, secretKey)))
            .forcePathStyle(true)
            .build();
    }
}
```

Use S3-compatible **access key/secret**, generated in Supabase under **Storage → S3 Access Keys** (separate from the `service_role` key).

Service layer uploads the file, stores `storageKey` in the `Model3D` row, and generates a **presigned GET URL** (short-lived) whenever the frontend viewer needs to fetch the file — this keeps the bucket private.

```java
public String getPresignedDownloadUrl(String key) {
    S3Presigner presigner = S3Presigner.create(); // configured same as S3Client
    GetObjectRequest getReq = GetObjectRequest.builder().bucket("models").key(key).build();
    PresignedGetObjectRequest presigned = presigner.presignGetObject(b -> b
        .signatureDuration(Duration.ofMinutes(10))
        .getObjectRequest(getReq));
    return presigned.url().toString();
}
```

### 2.6 Key REST endpoints

| Method | Path | Access | Purpose |
|---|---|---|---|
| POST | `/api/auth/register` | public | create customer account |
| POST | `/api/auth/login` | public | returns JWT |
| GET | `/api/services` | public | list active printing services |
| POST | `/api/admin/services` | ADMIN | create/edit service offering |
| POST | `/api/models` | CUSTOMER/ADMIN | upload STL/OBJ (multipart) |
| GET | `/api/models/{id}/view-url` | authenticated | presigned URL for the Three.js viewer |
| POST | `/api/orders` | CUSTOMER | place a print order against a model + service |
| GET | `/api/orders/mine` | CUSTOMER | customer's own order history |
| GET | `/api/admin/orders` | ADMIN | all orders, with status update endpoint |
| PATCH | `/api/admin/orders/{id}/status` | ADMIN | move order through PENDING→...→COMPLETED |

### 2.7 application.properties

```properties
spring.datasource.url=${DATABASE_URL}
spring.datasource.username=${DATABASE_USER}
spring.datasource.password=${DATABASE_PASSWORD}
spring.jpa.hibernate.ddl-auto=update
spring.servlet.multipart.max-file-size=50MB
spring.servlet.multipart.max-request-size=50MB

supabase.s3.endpoint=${SUPABASE_S3_ENDPOINT}
supabase.s3.access-key=${SUPABASE_S3_ACCESS_KEY}
supabase.s3.secret-key=${SUPABASE_S3_SECRET_KEY}

jwt.secret=${JWT_SECRET}
jwt.expiration-ms=86400000

cors.allowed-origin=${FRONTEND_ORIGIN}
```

All values come from environment variables so nothing sensitive is committed — set them in Render's dashboard (Step 5).

### 2.8 Run locally

`backend/.env.example` lists every variable the app needs — copy the values in (from Step 1's
Supabase project) and export them, then run:

```bash
cd backend
export DATABASE_URL=jdbc:postgresql://<supabase-pooler-host>:6543/postgres
export DATABASE_USER=postgres
export DATABASE_PASSWORD=<your-supabase-db-password>
export SUPABASE_S3_ENDPOINT=https://<project-ref>.supabase.co/storage/v1/s3
export SUPABASE_S3_ACCESS_KEY=<key>
export SUPABASE_S3_SECRET_KEY=<secret>
export JWT_SECRET=$(openssl rand -base64 32)
export FRONTEND_ORIGIN=http://localhost:5500
# optional — see Step 6, bootstraps an admin account automatically on first run:
export ADMIN_EMAIL=admin@example.com
export ADMIN_PASSWORD=change-me-now
./mvnw spring-boot:run
```

Backend runs on `http://localhost:8080`. The included `DataSeeder` (`backend/src/main/java/com/edgeextrude/printshop/config/DataSeeder.java`) also seeds three default printing services (FDM-PLA, FDM-PETG, Resin) on first startup so the Services page isn't empty.

---

## 3. Frontend — static site with Three.js viewer

Plain HTML/CSS/vanilla JS keeps this deployable to Vercel with zero build step (simplest for a prototype). No framework required.

```
frontend/
├── index.html          # Home page
├── services.html        # Services available
├── order.html            # Order printing service (upload + quote + checkout)
├── viewer.html            # Standalone 3D model view page
├── admin/
│   ├── dashboard.html
│   ├── services.html
│   └── orders.html
├── css/
│   └── blueprint.css     # shared minimalist blueprint theme
├── js/
│   ├── api.js             # fetch wrapper + JWT storage
│   ├── viewer.js           # Three.js STL/OBJ loader logic
│   ├── auth.js
│   └── admin.js
└── vercel.json
```

### 3.1 Blueprint / prototype aesthetic (CSS approach)

Core idea: white/near-white background with a faint **grid**, thin **cyan-blue (#0057b8 / #1e5fa8) line-art**, monospace or technical font, no drop shadows, no rounded corners — like an engineering drawing.

```css
/* css/blueprint.css */
:root {
  --blueprint-blue: #0f4c81;
  --blueprint-line: #1e5fa8;
  --grid: rgba(30, 95, 168, 0.08);
  --paper: #fafcff;
  --ink: #12233d;
}

* { box-sizing: border-box; }

body {
  margin: 0;
  background:
    linear-gradient(var(--grid) 1px, transparent 1px) 0 0 / 24px 24px,
    linear-gradient(90deg, var(--grid) 1px, transparent 1px) 0 0 / 24px 24px,
    var(--paper);
  color: var(--ink);
  font-family: "JetBrains Mono", "IBM Plex Mono", ui-monospace, monospace;
}

header, nav, .panel, .card {
  border: 1px solid var(--blueprint-line);
  border-radius: 0;
  background: rgba(255,255,255,0.6);
}

h1, h2, h3 {
  text-transform: uppercase;
  letter-spacing: 0.08em;
  font-weight: 500;
}

button, .btn {
  border: 1px solid var(--blueprint-line);
  background: transparent;
  color: var(--blueprint-blue);
  padding: 0.5rem 1rem;
  border-radius: 0;
  font-family: inherit;
  cursor: pointer;
}
button:hover, .btn:hover { background: var(--blueprint-blue); color: white; }

.dimension-label {
  font-size: 0.7rem;
  color: var(--blueprint-line);
  border-bottom: 1px dashed var(--blueprint-line);
}
```

Use thin corner "crop marks" (`::before`/`::after` with border fragments) on cards/panels to reinforce the technical-drawing feel, and keep all imagery as line icons (no photos) — SVG outline icons in `var(--blueprint-line)`.

### 3.2 Three.js STL/OBJ viewer

Load Three.js via CDN (no bundler needed):

```html
<!-- viewer.html -->
<script type="importmap">
{
  "imports": {
    "three": "https://unpkg.com/three@0.164.0/build/three.module.js",
    "three/addons/": "https://unpkg.com/three@0.164.0/examples/jsm/"
  }
}
</script>
<script type="module" src="js/viewer.js"></script>
```

```javascript
// js/viewer.js
import * as THREE from "three";
import { OrbitControls } from "three/addons/controls/OrbitControls.js";
import { STLLoader } from "three/addons/loaders/STLLoader.js";
import { OBJLoader } from "three/addons/loaders/OBJLoader.js";
import { fetchViewUrl } from "./api.js";

const canvas = document.getElementById("viewer-canvas");
const scene = new THREE.Scene();
scene.background = new THREE.Color(0xfafcff);

const camera = new THREE.PerspectiveCamera(45, canvas.clientWidth / canvas.clientHeight, 0.1, 1000);
camera.position.set(80, 80, 80);

const renderer = new THREE.WebGLRenderer({ canvas, antialias: true });
renderer.setSize(canvas.clientWidth, canvas.clientHeight);

const controls = new OrbitControls(camera, renderer.domElement);

// blueprint-style grid + wireframe-ish lighting
scene.add(new THREE.GridHelper(200, 20, 0x1e5fa8, 0xcfe0f5));
scene.add(new THREE.AmbientLight(0xffffff, 0.6));
const dir = new THREE.DirectionalLight(0xffffff, 0.8);
dir.position.set(1, 1, 1);
scene.add(dir);

const material = new THREE.MeshStandardMaterial({
  color: 0x0f4c81, metalness: 0.1, roughness: 0.6, wireframe: false
});

async function loadModel(modelId, format) {
  const url = await fetchViewUrl(modelId);       // calls backend for a presigned URL
  const loader = format === "obj" ? new OBJLoader() : new STLLoader();

  loader.load(url, (result) => {
    const mesh = format === "obj"
      ? result
      : new THREE.Mesh(result, material);
    centerAndScale(mesh);
    scene.add(mesh);
  });
}

function centerAndScale(object) {
  const box = new THREE.Box3().setFromObject(object);
  const size = box.getSize(new THREE.Vector3());
  const center = box.getCenter(new THREE.Vector3());
  object.position.sub(center);
  const maxDim = Math.max(size.x, size.y, size.z);
  const scale = 60 / maxDim;
  object.scale.setScalar(scale);
}

function animate() {
  requestAnimationFrame(animate);
  controls.update();
  renderer.render(scene, camera);
}
animate();

const params = new URLSearchParams(location.search);
loadModel(params.get("modelId"), params.get("format"));
```

### 3.3 Pages

- **`index.html`** (Home) — hero with a rotating sample model, short pitch, links to Services / Order / Login.
- **`services.html`** — cards pulled from `GET /api/services` (material, price per gram, base fee).
- **`order.html`** — upload STL/OBJ (`POST /api/models`, multipart) → shows it in the embedded viewer → pick a service → shows an auto quote → `POST /api/orders`.
- **`viewer.html`** — standalone, shareable model viewer (`viewer.html?modelId=123&format=stl`).
- **`admin/dashboard.html`** — order counts by status, quick links.
- **`admin/services.html`** — CRUD for `Service3D`.
- **`admin/orders.html`** — table of all orders with a status dropdown (`PATCH /api/admin/orders/{id}/status`).

### 3.4 Auth + role-gated navigation

`js/auth.js` stores the JWT in `localStorage`, decodes its payload client-side (base64) to read `role`, and:
- Redirects non-admins away from anything under `/admin/`.
- Toggles nav links (`Admin Dashboard` link only rendered if `role === "ADMIN"`).

This is a UX convenience only — **the backend's `@PreAuthorize`/`SecurityConfig` role checks are the actual security boundary**, since frontend checks can be bypassed.

### 3.5 vercel.json

```json
{
  "rewrites": [
    { "source": "/(.*)", "destination": "/$1" }
  ]
}
```

(Static site needs no build step, so this just ensures clean routing for direct links like `/viewer.html`.)

### 3.6 Pointing frontend at the backend

The actual implementation splits this into three small files so the API URL is a **one-line edit**
after deploying, without touching any logic:

- `js/env.js` — a plain (non-module) script, loaded first on every page. Locally it's left
  commented out; for production, uncomment and set `window.__API_BASE__` to your Render URL:
  ```javascript
  window.__API_BASE__ = "https://YOUR-RENDER-APP.onrender.com/api";
  ```
- `js/config.js` — reads that value, falling back to `http://localhost:8080/api` for local dev:
  ```javascript
  export const API_BASE = window.__API_BASE__ || "http://localhost:8080/api";
  ```
- `js/api.js` — the fetch wrapper (JWT header injection, JSON handling, 401 auto-logout) that
  imports `API_BASE` from `config.js`. See the full file in the repo.

Every HTML page loads `<script src="/js/env.js"></script>` in `<head>`, before any module script,
so `window.__API_BASE__` is set before `config.js` reads it.

---

## 4. Deploy backend to Render (free tier)

1. Push `backend/` to a GitHub repo.
2. In Render: **New → Web Service** → connect the repo, root directory `backend/`.
3. Runtime: **Docker** (simplest for Spring Boot) or Render's native Java runtime with:
   - Build command: `./mvnw clean package -DskipTests`
   - Start command: `java -jar target/printshop-0.0.1-SNAPSHOT.jar`
4. Add environment variables (from Step 2.7/2.8): `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`, `SUPABASE_S3_ENDPOINT`, `SUPABASE_S3_ACCESS_KEY`, `SUPABASE_S3_SECRET_KEY`, `JWT_SECRET`, `FRONTEND_ORIGIN` (your Vercel URL, added after Step 5).
5. Deploy. Note the resulting URL, e.g. `https://printshop-api.onrender.com`.

Free tier note: the service spins down after ~15 min idle and cold-starts on the next request (~30–60s delay) — fine for a prototype/demo, mention this to users/testers.

---

## 5. Deploy frontend to Vercel (free tier)

1. Push `frontend/` to a GitHub repo (can be the same repo, different folder — set Vercel's **Root Directory** to `frontend/`).
2. In Vercel: **New Project** → import the repo → Root Directory = `frontend` → Framework preset = "Other" (no build step) → Deploy.
3. Update `js/api.js`'s `API_BASE` to your real Render URL, commit, redeploy (or use a Vercel environment variable + a tiny build step if you prefer not to hardcode).
4. Note your Vercel URL, e.g. `https://printshop.vercel.app`.
5. Go back to Render and set `FRONTEND_ORIGIN=https://printshop.vercel.app`, redeploy the backend so CORS allows it.

---

## 6. Seed data & first admin user

There's no public "become admin" endpoint (by design). Two ways to get the first admin account:

**Preferred — env vars (already implemented):** set `ADMIN_EMAIL` and `ADMIN_PASSWORD` on the
backend (locally in your shell, or as Render environment variables in Step 4). On startup,
`DataSeeder` creates that admin account automatically **if no admin exists yet** — then just log in
on the frontend with those credentials. Safe to leave set permanently; it no-ops once an admin exists.

**Fallback — manual promote:**
1. Register a normal account via `/api/auth/register` (through the UI or `curl`).
2. In Supabase's **Table Editor**, open `app_user`, find that row, change `role` from `CUSTOMER` to `ADMIN`.
3. Log in again on the frontend to get a fresh JWT with the `ADMIN` role.

---

## 7. End-to-end smoke test checklist

- [ ] Register + login as a customer
- [ ] Home page loads, nav links correct for a logged-out visitor
- [ ] Services page lists at least one seeded service (add one as admin first)
- [ ] Upload an STL file on the Order page → model renders in the embedded viewer
- [ ] Submit an order → appears under "My Orders"
- [ ] Log in as admin → see the order under Admin → Orders → change status → customer sees updated status
- [ ] Standalone `/viewer.html?modelId=...` link works when shared directly

---

## 8. Later improvements (not required for the prototype)

- Real payment integration (Stripe) before "Order" becomes a paid checkout.
- Volume/weight estimation from the actual mesh (currently a manual/admin-set estimate) to auto-price by material density.
- Signed upload URLs (client uploads straight to Supabase) instead of proxying multipart through the backend, once file sizes grow.
- Automated tests (JUnit + Testcontainers for the backend; Playwright for the frontend flows).
