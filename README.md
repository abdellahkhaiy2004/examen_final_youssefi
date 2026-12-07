# E-Bank: microservices, CQRS & Event Sourcing

Proof of concept for a bank: customers manage their **beneficiaries** and **transfers**.
The backend applies **CQRS** and **Event Sourcing** (Axon Framework + Axon Server), runs on **Spring Cloud**
(Eureka, Config Server, reactive Gateway), and has a read-only **AI assistant** (Spring AI + OpenAI)
that queries the business services through the **Model Context Protocol (MCP)**.
The web interface is built with **Angular**.

## Modules

| Module | Role | Port |
|---|---|---|
| `common-api` | Shared commands, events, queries, enums and DTOs | - |
| `discovery-service` | Eureka server | 8761 |
| `config-service` | Spring Cloud Config Server (`config-repo/`) | 8888 |
| `gateway-service` | Spring Cloud Gateway (WebFlux), single entry point | 8080 |
| `beneficiary-service` | Beneficiaries: CQRS/ES + MCP server | 8081 |
| `transfer-service` | Transfers: CQRS/ES + MCP server | 8082 |
| `chat-bot-service` | AI assistant: Spring AI + MCP client | 8083 |
| `bank-frontend` | Angular web application | 4200 |
| Axon Server | Event store and message bus | 8024 (UI) / 8124 (gRPC) |

### Business rules
- **Beneficiary**: the RIB is 24 digits with a valid check key, and the type is `PHYSIQUE` or `MORALE`.
- **Transfer**: the amount must be strictly greater than 100 DH, the balance must be sufficient (simulated at 10 000 DH), and the beneficiary must exist.
  A transfer starts as `PENDING`. An `INSTANT` transfer is executed immediately.
- **Transfer states**: from `PENDING` a transfer can go to `EXECUTED`, `REJECTED` or `CANCELED`. These three states are final.

## Prerequisites

- Java 21 and Maven 3.9+
- Node.js 22 and npm (only for running the frontend outside Docker)
- Docker and Docker Compose
- An OpenAI API key (only needed for the assistant)

## Configuration

Create a `.env` file at the project root. It is ignored by Git, so never commit it:

```properties
OPENAI_API_KEY=your-openai-key
OPENAI_MODEL=gpt-4o-mini
```

Without a key, everything works except the assistant's answers.

## Run with Docker Compose (recommended)

```bash
mvn -B clean package -DskipTests          # build the jars used by the Dockerfiles
docker compose up -d --build --wait       # start the whole platform
```

| Application | URL |
|---|---|
| Web app | http://localhost:4200 |
| Gateway | http://localhost:8080 |
| Eureka | http://localhost:8761 |
| Axon Server dashboard | http://localhost:8024 |
| Swagger (beneficiaries / transfers) | http://localhost:8081/swagger-ui.html, http://localhost:8082/swagger-ui.html |

In Docker, the read models are stored in PostgreSQL, with one database per service.
To stop the platform, run `docker compose down`. Add `-v` to also delete the data.

## Run locally (development)

1. Start Axon Server:
   ```bash
   docker run -d --name axonserver -p 8024:8024 -p 8124:8124 \
     -e AXONIQ_AXONSERVER_STANDALONE=true axoniq/axonserver:2024.2.11
   ```
2. Build all modules: `mvn -B clean install`
3. Start the services in this order. Use one terminal per service, or your IDE:
   ```bash
   java -jar discovery-service/target/discovery-service-1.0.0.jar
   java -jar config-service/target/config-service-1.0.0.jar
   java -jar beneficiary-service/target/beneficiary-service-1.0.0.jar
   java -jar transfer-service/target/transfer-service-1.0.0.jar
   java -jar chat-bot-service/target/chat-bot-service-1.0.0.jar
   java -jar gateway-service/target/gateway-service-1.0.0.jar
   ```
4. Start the frontend:
   ```bash
   cd bank-frontend
   npm install
   npm start            # http://localhost:4200
   ```

In local mode, the read models use in-memory H2 databases. The consoles are at `/h2-console`, user `sa`, empty password.

## Tests

```bash
mvn -B clean verify                      # backend unit tests (Axon test fixtures, JUnit, MockMvc)
cd bank-frontend && npm test -- --watch=false   # frontend unit tests (Vitest)
```

Valid RIBs you can use: `011780000012345678901296`, `181010000009876543210958`, `225330000000000055550146`.

## Main API (through the gateway)

| Method | Path | Description |
|---|---|---|
| POST | `/beneficiary-service/api/commands/beneficiaries` | Create a beneficiary |
| GET | `/beneficiary-service/api/queries/beneficiaries` | List beneficiaries |
| POST | `/transfer-service/api/commands/transfers` | Create a transfer (`NORMAL` or `INSTANT`) |
| PUT | `/transfer-service/api/commands/transfers/{id}/execute` \| `reject` \| `cancel` | Change the status of a `PENDING` transfer |
| GET | `/transfer-service/api/queries/transfers` | List transfers |
| GET | `/{service}/api/commands/{resource}/{id}/events` | Event history from the event store |
| POST | `/chat-bot-service/api/chat` | Ask the assistant (`{"message": "...", "conversationId": "..."}`) |

## CI/CD

GitHub Actions (`.github/workflows/ci-cd.yml`) runs on every push to `main`:
1. backend build and tests,
2. frontend build,
3. build of the 7 Docker images, pushed to GHCR,
4. deployment with Docker Compose, then smoke tests through the gateway.

## Author

Abdellah Khaiy, GLSID (3rd year), ENSET Mohammedia, Université Hassan II de Casablanca.
Supervised by Pr. Mohamed Youssfi.
