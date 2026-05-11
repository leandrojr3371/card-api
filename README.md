# 💳 Card Management API

A secure RESTful API for credit card number management, built with Java 22, Spring Boot 3.5, MySQL, and Apache Kafka.

Designed with **PCI-DSS compliance principles** — card numbers are never stored in plain text, never logged, and never returned in any API response.

## 🚀 Getting Started

### Prerequisites
- Java 22+
- Docker Desktop
- IntelliJ IDEA

### 1. Clone the repository
```bash
git clone https://github.com/leandrojr3371/card-api.git
cd card-api
```

### 2. Start infrastructure
```bash
docker compose up -d
```
Starts MySQL, Zookeeper, and Kafka. Wait a few seconds for MySQL to be ready.

### 3. Run in IntelliJ

Open **Run → Edit Configurations** and set the environment variable:
```
SPRING_PROFILES_ACTIVE=local
```
Click **Run** ▶️

### 4. Expected startup
```
Flyway: Migrating schema to version 1 - create users table  ✅
Flyway: Migrating schema to version 2 - create cards tables ✅
Flyway: Migrating schema to version 3 - add card status     ✅
Tomcat started on port 8080
Started CardApiApplication
```

### 5. Access Swagger UI
```
http://localhost:8080/swagger-ui.html
```

**Authenticate:**
1. `POST /api/v1/auth/register` — create your user
2. `POST /api/v1/auth/login` — get JWT token
3. Click **Authorize** 🔒 — paste the token

---

## 📋 API Endpoints

### Authentication
| Method | Endpoint | Description | Auth |
|--------|----------|-------------|------|
| POST | `/api/v1/auth/register` | Register new user | ❌ |
| POST | `/api/v1/auth/login` | Login and get JWT token | ❌ |

### Cards
| Method | Endpoint | Description | Auth |
|--------|----------|-------------|------|
| POST   | `/api/v1/cards` | Insert a single card | ✅ |
| GET    | `/api/v1/cards` | List cards with pagination and status filter | ✅ |
| GET    | `/api/v1/cards/{id}` | Get a single card by ID | ✅ |
| POST   | `/api/v1/cards/lookup?cardNumber=` | Look up card by number | ✅ |
| PATCH  | `/api/v1/cards/{id}/block` | Block card — fraud/theft | ✅ |
| PATCH  | `/api/v1/cards/{id}/unblock` | Unblock a blocked card | ✅ |

### Batches
| Method | Endpoint | Description | Auth |
|--------|----------|-------------|------|
| POST | `/api/v1/batches` | Upload TXT file for async processing | ✅ |
| GET | `/api/v1/batches` | List batches with pagination and status filter | ✅ |
| GET | `/api/v1/batches/{id}` | Get batch processing status | ✅ |

---

## 📁 TXT File Format

```
DESAFIO-HYPERATIVA           20180524LOTE0001000010
C2     4456897999999999
C1     4456897922969999
C3     4456897999999998
LOTE0001000010
```

| Section | Field | Description |
|---------|-------|-------------|
| Header | Name [01-29] | File identifier |
| Header | Date [30-37] | Format: YYYYMMDD |
| Header | Batch [38-45] | Batch name: LOTE0001 |
| Card | Identifier [01-01] | Line ID: C1, C2... |
| Card | Number [08-26] | Full card number |
| Footer | Batch [01-08] | Same batch name as header |

---

## 🏗️ Architecture

Follows **Clean Architecture** — dependencies always point inward.

```
card-api/
├── domain/           # Entities, exceptions — pure Java, no frameworks
├── application/      # Use cases: services, TXT file parser
├── infrastructure/   # JWT, encryption, repositories, Kafka, storage
└── presentation/     # Controllers, DTOs, exception handler
```

### Async Batch Processing
```
POST /api/v1/batches
        ↓
Parse + validate TXT → Save batch (PENDING) → Persist file to disk
        ↓
Publish batchId to Kafka → Return 202 immediately
        ↓
KafkaConsumer: idempotency check → re-parse file → INSERT IGNORE per card
        ↓
Status → COMPLETED / FAILED → File deleted
```

---

## 🔒 Security Design

### Card Number Protection
| Layer | Mechanism | Details |
|-------|-----------|---------|
| Storage | AES-256-CBC | Encrypted at rest — random IV per encryption |
| Lookup | SHA-256 hash | O(1) search — no decryption needed |
| API responses | Never returned | Not in any endpoint — PCI-DSS |
| Logs | Never logged | Excluded from all log output |
| Database | UNIQUE constraint | Prevents duplicates at DB level |

### Authentication
- **JWT** — HMAC-SHA256, 256-bit key, 24h expiration
- **BCrypt** — password hashing, strength 10
- **Stateless** — no server-side session storage

---

## 💳 Card Lifecycle

Cards are **never deleted** — PCI-DSS requires full audit trail.

```
Register → ACTIVE
              ↓
       PATCH /block       → BLOCKED
       PATCH /unblock     → ACTIVE
```

| Status | Payment Authorization |
|--------|----------------------|
| `ACTIVE` | ✅ Authorized |
| `BLOCKED` | ❌ Declined — can be unblocked |
| `CANCELLED` | ❌ Declined — permanent |

---

## 🔁 Idempotency

Safe for retries at every level:

| Level | Mechanism | Behavior |
|-------|-----------|----------|
| Batch | `existsByBatchName` | Same file → 409 Conflict |
| Card | MySQL `INSERT IGNORE` | Duplicate → silently skipped |
| Kafka consumer | Status check | Already processed → skip |
| Retry | ExponentialBackOff | 2s → 4s → 8s → Dead Letter Topic |

---

## 📄 Pagination

All list endpoints support pagination and optional status filter:

```
GET /api/v1/cards?page=0&size=20&status=BLOCKED
GET /api/v1/batches?page=0&size=20&status=COMPLETED
```

```json
{
  "content": [...],
  "page": 0,
  "size": 20,
  "totalElements": 15000,
  "totalPages": 750,
  "last": false
}
```

---

## 🧪 Running Tests

```bash
mvn test
```

| Test Class | Coverage |
|---|---|
| `EncryptionServiceTest` | AES-256 encrypt/decrypt, SHA-256, random IV |
| `TxtFileParserTest` | Valid parsing, invalid formats, edge cases |
| `CardServiceTest` | Insert, lookup, block, unblock, duplicates |
| `AuthServiceTest` | Login, register, password hashing |

---

## 🌍 Environment Profiles

| Profile | File | Purpose |
|---------|------|---------|
| `local` | `application-local.yml` | Local development |
| `prod` | `application-prod.yml` | Production — env vars only |

### Production environment variables
```bash
export DB_URL=jdbc:mysql://prod-host:3306/carddb
export DB_USERNAME=produser
export DB_PASSWORD=prodpass
export JWT_SECRET=your-256-bit-secret
export AES_SECRET=your-32-char-aes-key
export KAFKA_BOOTSTRAP_SERVERS=kafka-prod:9092
```

> In production: secrets come from AWS Secrets Manager or HashiCorp Vault.

---

## 🐳 Docker Commands

```bash
docker compose up -d        # start infrastructure
docker compose down         # stop containers
docker compose down -v      # reset database
```

---

## 🛠️ Tech Stack

| Technology | Version | Purpose |
|---|---|---|
| Java | 22 | Language |
| Spring Boot | 3.5.x | Framework |
| Spring Security | 6.x | Authentication |
| MySQL | 8.0 | Database |
| Apache Kafka | 3.9 | Async processing |
| Flyway | 11.x | Schema versioning |
| JJWT | 0.12.6 | JWT tokens |
| Bouncy Castle | 1.78 | AES-256 encryption |
| SpringDoc | 2.8.x | Swagger / OpenAPI 3 |
| Docker Compose | - | Local infrastructure |
