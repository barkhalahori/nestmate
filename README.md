# NestMate 🏠

A microservices-based platform for finding compatible flatmates. Landlords post listings, seekers save their lifestyle preferences, and the platform ranks listings by how well they fit.

Built with **Spring Boot**, **React**, **Kafka**, **JWT**, **MySQL**, **Stripe** and a locally hosted LLM (**Ollama + Llama 3.2**).

> This is a learning project built to practise service boundaries, token-based auth and event-driven messaging. The [Known limitations](#known-limitations--roadmap) section lists exactly what is and isn't finished.

---

## Architecture

```mermaid
flowchart LR
    FE["React app :3000"] --> GW["API Gateway :8080"]
    FE -. "direct call" .-> CB["chatbot-service :8086"]
    GW --> US["user-service :8081"]
    GW --> LS["listing-service :8082"]
    GW --> MS["matching-service :8084"]
    GW --> PS["payment-service :8085"]
    MS -- "REST" --> US
    MS -- "REST" --> LS
    LS -- "listing-created" --> K[("Kafka")]
    K --> NS["notification-service :8083"]
    PS --> ST["Stripe"]
    CB --> OL["Ollama · Llama 3.2"]
```

| Service | Port | Responsibility |
|---|---|---|
| api-gateway | 8080 | Single entry point for the React app; path-based routing and CORS (Spring Cloud Gateway) |
| user-service | 8081 | Register, login, JWT access/refresh tokens, user profiles (preferences), Google OAuth2 |
| listing-service | 8082 | Create and read flatmate listings; publishes a Kafka event when a listing is created |
| notification-service | 8083 | Kafka consumer for `listing-created` events |
| matching-service | 8084 | Fetches a seeker's profile and all listings, scores and ranks them |
| payment-service | 8085 | Stripe PaymentIntent creation, payment history, duplicate-payment prevention |
| chatbot-service | 8086 | Chat endpoint backed by a local Llama 3.2 model via Ollama |

Each service owns its own data (separate MySQL database for users, listings and payments) and is started and deployed independently.

## Tech stack

- **Backend:** Java 21, Spring Boot 4.0.x (gateway on 3.2.5), Spring Security, Spring Cloud Gateway, Spring Data JPA, Lombok, Maven
- **Messaging:** Apache Kafka (KRaft mode)
- **Database:** MySQL
- **Frontend:** React 19, React Router 6, Axios
- **Auth:** JWT (JJWT), Google OAuth2
- **Payments:** Stripe Java SDK
- **AI:** Ollama + Llama 3.2, running locally

---

## What works today

- **Auth:** register as Seeker or Landlord, log in, receive a 15-minute access token and a 7-day refresh token. The React app refreshes an expired access token automatically and retries the failed request (Axios interceptor).
- **Profiles:** seekers save preferences (location, budget, vegetarian, gender preference, AC, electricity included).
- **Listings:** landlords post listings; any logged-in user can browse them.
- **Matching:** seekers get listings ranked by a weighted compatibility score (see [How matching works](#how-matching-works)).
- **Events:** creating a listing publishes a `listing-created` event to Kafka; notification-service consumes it. If Kafka is down, the listing is still saved, the request is delayed by a few seconds (producer timeouts 2-3s), and a warning is logged.
- **Payments:** creates a real Stripe PaymentIntent for a fixed ₹99 verification fee (the price and the payer are set on the server), blocks a second payment from the same user, and verifies the signature on the Stripe webhook.
- **Chatbot:** a floating chat widget answers general questions through a locally hosted Llama 3.2 model.

---

## Getting started

### Prerequisites

- JDK 21 or newer
- MySQL 8
- Apache Kafka (KRaft mode, no ZooKeeper needed)
- Node.js 18 or newer
- [Ollama](https://ollama.com)

Maven is **not** required; every service includes the Maven wrapper (`mvnw`).

### 1. Clone

```bash
git clone https://github.com/barkhalahori/nestmate.git
cd nestmate
```

### 2. Create the databases

```sql
CREATE DATABASE nestmate_users;
CREATE DATABASE nestmate_listings;
CREATE DATABASE nestmate_payments;
```

Tables are created automatically on first start (`ddl-auto=update`).

### 3. Create the config files

`application.properties` is git-ignored because it holds secrets. Every service ships an `application.properties.example`; copy it:

```powershell
# Windows (PowerShell)
Get-ChildItem */src/main/resources/application.properties.example | ForEach-Object { Copy-Item $_.FullName ($_.FullName -replace '\.example$','') }
```
```bash
# macOS / Linux
for f in */src/main/resources/application.properties.example; do cp "$f" "${f%.example}"; done
```

Then edit the copies:

- **user-service, listing-service, payment-service:** set your MySQL username and password.
- **payment-service:** set `stripe.secret.key` to your Stripe **test** key.
- **user-service, listing-service, payment-service:** also set `jwt.secret` to a long random string (at least 32 characters). **All three must use the same value**, because user-service signs the tokens and the other two verify them. Generation commands are below.
- **user-service** reads Google OAuth credentials from environment variables. Set them before starting it (any placeholder value is enough if you don't need Google sign-in):

```powershell
$env:GOOGLE_CLIENT_ID="your_client_id"; $env:GOOGLE_CLIENT_SECRET="your_client_secret"
```
```bash
export GOOGLE_CLIENT_ID=your_client_id GOOGLE_CLIENT_SECRET=your_client_secret
```

Generate a value for `jwt.secret` with:

```powershell
# Windows (PowerShell)
$b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
```
```bash
# macOS / Linux
openssl rand -base64 48
```
### 4. Start Kafka and Ollama

```bash
# from your Kafka folder (Windows)
.\bin\windows\kafka-server-start.bat .\config\server.properties
# macOS / Linux: bin/kafka-server-start.sh config/server.properties
```

Follow the [Kafka quickstart](https://kafka.apache.org/quickstart) for the one-time KRaft storage format step if this is a fresh install.

```bash
ollama pull llama3.2     # first time only (~2 GB)
ollama serve             # skip if Ollama is already running in the background
```

### 5. Start the services

Use one terminal per service, in this order, with the gateway last:

```bash
cd user-service && ./mvnw spring-boot:run          # Windows: .\mvnw spring-boot:run
cd listing-service && ./mvnw spring-boot:run
cd notification-service && ./mvnw spring-boot:run
cd matching-service && ./mvnw spring-boot:run
cd payment-service && ./mvnw spring-boot:run
cd chatbot-service && ./mvnw spring-boot:run
cd api-gateway && ./mvnw spring-boot:run
```

Each should finish with `Started ...Application`.

### 6. Start the frontend

```bash
cd nestmate-frontend
npm install
npm start
```

Open http://localhost:3000.

### Try it

1. Register as a **Landlord**, log in and post a listing. The notification-service terminal prints `Notification received: ...`.
2. Register as a **Seeker**, save your profile, then open **Matches**.

---

## API reference

Requests from the React app go to the gateway at `http://localhost:8080`, except the chatbot (see note below the tables).

"Token required" means the service itself rejects requests without a valid JWT in the `Authorization: Bearer <token>` header.

### Auth (user-service)
| Method | Endpoint | Description | Token required |
|---|---|---|---|
| POST | /auth/register | Register (`name`, `email`, `password`, `role`: `SEEKER` or `LANDLORD`) | No |
| POST | /auth/login | Returns access and refresh tokens | No |
| POST | /auth/refresh | Exchanges a refresh token for a new access token | No |

### Profile (user-service)
| Method | Endpoint | Description | Token required |
|---|---|---|---|
| POST | /profile | Save the seeker's preferences | Yes (own data only) |
| GET | /profile/{userId} | Get a user's preferences | Yes (own data only) |

### Listings (listing-service)
| Method | Endpoint | Description | Token required      |
|---|---|---|---------------------|
| POST | /listings | Create a listing | Yes (LANDLORD role) |
| GET | /listings | List all listings | Yes                 |
| GET | /listings/user/{userId} | Listings posted by one user | Yes                 |

### Matching (matching-service)
| Method | Endpoint | Description | Token required |
|---|---|---|---|
| GET | /match/{userId} | Ranked listings for that seeker | Yes (own data only; the token is forwarded to user-service and listing-service, which validate it) |

### Payments (payment-service)
| Method | Endpoint | Description | Token required |
|---|---|---|---|
| POST | /payments/create-intent | Create a Stripe PaymentIntent | Yes (payer taken from the token; price fixed on the server) |
| POST | /payments/webhook | Mark a payment as successful | No login (Stripe calls it); verified by Stripe signature |
| GET | /payments/{userId} | Payment history | Yes (own data only) |

### Chatbot (chatbot-service)
| Method | Endpoint | Description | Token required |
|---|---|---|---|
| POST | /chat | Send a message to the chatbot | No |

> The chatbot widget calls chatbot-service directly on port 8086; there is no `/chat` route on the gateway yet.
>
> Google sign-in is implemented on the backend (`GET http://localhost:8081/oauth2/authorization/google`) and returns an access token as JSON. It is not connected to the React UI yet, and new Google users are always created as `SEEKER`.

---

## How matching works

1. matching-service loads the seeker's profile from user-service and all listings from listing-service (forwarding the seeker's token).
2. Listings with no free beds, or whose status is not `AVAILABLE`, are dropped.
3. Each remaining listing gets a score. Every rule is a yes/no check, and its weight is added when it matches:

| Rule | Weight |
|---|---|
| Listing location contains the preferred location (case-insensitive) | 0.35 |
| Rent is at or below the seeker's maximum budget | 0.25 |
| Vegetarian preference matches | 0.15 |
| Listing accepts any gender, or the seeker's preferred gender | 0.10 |
| AC requirement matches | 0.08 |
| Electricity-included preference matches | 0.07 |

4. Listings are sorted by score, highest first. The weights add up to 1.0, so a score of 0.90 is shown as 90%.

This is a rule-based weighted score, not a trained model. Possible next steps are graded scoring (for example, how close the rent is to the budget) and learning the weights from user feedback.

---

## Design decisions

- **Database per service.** No service reads another's tables; matching-service gets data through the other services' APIs.
- **Kafka for notifications.** listing-service publishes an event and does not wait for, or depend on, notification-service.
- **Stateless JWT with two tokens.** A short-lived access token limits damage if it leaks; a longer-lived refresh token keeps users signed in.
- **Gateway as the frontend's entry point.** The React app needs one address, and CORS is configured in one place.

## Known limitations & roadmap

- **Payments are incomplete.** The frontend has no Stripe.js card form, so no real card payment can complete end to end. The webhook's signature verification has been tested with locally signed requests, not with real Stripe events.
- **Roles are enforced in one place.** `POST /listings` requires `LANDLORD`. Listings, profiles and payments take the owner from the verified JWT, and reading another user's profile or payments returns 403. Roles are account types chosen at registration (validated as SEEKER or LANDLORD), not an admin privilege system.
- **Refresh tokens are stateless**, so they cannot be revoked before they expire. Planned: store them in the database, rotate on use, add logout.
- **Notifications are only logged.** Email or push delivery is not implemented.
- **Chatbot has no access to listing data**, so it can give generic or incorrect answers about what the platform offers.
- **Service-to-service calls use hardcoded `localhost` URLs.** Planned: configuration or service discovery.
- **Google sign-in is not wired into the React UI.**
- **Tests are minimal** (default context-load tests only).

---

## Project structure

```
nestmate/
├── api-gateway/          Spring Cloud Gateway
├── user-service/         auth, JWT, profiles, OAuth2
├── listing-service/      listings + Kafka producer
├── notification-service/ Kafka consumer
├── matching-service/     scoring and ranking
├── payment-service/      Stripe
├── chatbot-service/      Ollama client
└── nestmate-frontend/    React app
```

## Author

**Barkha Lahori**: [@barkhalahori](https://github.com/barkhalahori)
