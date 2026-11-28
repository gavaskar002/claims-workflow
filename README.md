# Claims Workflow Platform

A local claims platform for motor and property incidents. Claimants can submit a claim, track its status, provide requested information, and view the decision. Claims officers can pick up incoming claims, request information, and approve or reject claims.

Both roles use the same Angular application. Spring Security enforces access to the backend APIs.

## 1. Prerequisites

- JDK 17 or later
- Spring Tools Suite (STS) or Maven
- MySQL 8
- Node.js 22.x for Angular 18.2
- Postman for manual API testing
- Git to inspect commit history

The backend uses Spring Boot, Spring Data JPA, and MySQL. The frontend uses Angular 18. The [Angular compatibility table](https://angular.dev/reference/versions) lists supported Node.js versions.

## 2. Set up MySQL

Start MySQL. In MySQL Workbench, connect with a local administrator account and run the following SQL once. Replace the example password with your own local database password. If `claims_app` already exists, use its existing password and run only the applicable statements.

```sql
CREATE DATABASE IF NOT EXISTS claims_db CHARACTER SET utf8mb4;
CREATE USER 'claims_app'@'localhost'
    IDENTIFIED BY 'replace-with-your-local-password';
GRANT ALL PRIVILEGES ON claims_db.* TO 'claims_app'@'localhost';
```

Hibernate creates or updates the demo schema on startup. Records remain in MySQL when the application restarts.

## 3. Start the Spring Boot backend

### Option A — Spring Tools Suite

1. Open **File → Import → Maven → Existing Maven Projects**.
2. Select the `claims-workflow` folder containing `pom.xml` and click **Finish**.
3. Open **Run → Run Configurations → Spring Boot App** and select or create a launch configuration for `com.example.claims.ClaimsApplication`.
4. In the **Environment** tab, add `CLAIMS_DB_PASSWORD` with the password you set in MySQL.
5. Click **Run**. The STS console should show `Started ClaimsApplication`.

### Option B — Windows PowerShell

From the folder containing `pom.xml`, run:

```powershell
$env:CLAIMS_DB_PASSWORD = 'replace-with-your-local-password'
mvn spring-boot:run
```

The backend listens at `http://localhost:8080`. The default database is `claims_db` on MySQL port `3306`, using the `claims_app` user. Set `CLAIMS_DB_URL` or `CLAIMS_DB_USER` to override those defaults.

## 4. Run Kafka locally with Docker Desktop

These steps apply to the Kafka-enabled branch with `ClaimDecisionEvents` wired into the decision service. Spring Boot and MySQL run on the host. Docker runs the Kafka broker.

### 4.1 Start the broker

Start Docker Desktop in Linux container mode. In PowerShell, run:

```powershell
docker info
docker run -d --name claims-kafka -p 127.0.0.1:9092:9092 apache/kafka:3.9.1
docker logs --tail 30 claims-kafka
```

If the container already exists and is stopped, use `docker start claims-kafka`. See the [Apache Kafka Docker guide](https://kafka.apache.org/39/getting-started/docker/).

### 4.2 Create and describe the topic

After the broker is ready, run:

```powershell
docker exec claims-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --create --if-not-exists --topic claim-decisions --partitions 1 --replication-factor 1
docker exec claims-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --describe --topic claim-decisions
```

If the broker is still starting, wait a few seconds and retry the topic command.

## 5. Start the Angular 18 frontend

Keep Spring Boot running. In a second PowerShell window, open the project root and run:

```powershell
cd frontend
npm.cmd ci
npm.cmd start
```

Open [http://localhost:4200](http://localhost:4200).

| Role | Username | Demo password |
|---|---|---|
| Claimant | `claimant` | `demo123` |
| Claims officer | `officer` | `demo123` |

The demo buttons fill the login form. Select **Sign in** to enter the workspace. Credentials are held in memory for the current browser tab. Signing out or reloading clears the app session.

Angular calls relative URLs such as `/api/claims/mine`. The development proxy in `frontend/proxy.conf.json` forwards `/api/**` requests to `http://127.0.0.1:8080`. If the backend port changes, update the proxy target and restart Angular.

To build the frontend, run `npm.cmd run build` from `frontend`. The output is written under `frontend/dist`. A separate web server serving that build needs equivalent API routing.

## 6. Demo the claim workflow

Open the app in two tabs. Sign in as `claimant` in the first and `officer` in the second.

| Step | Role | Action | Expected result |
|---|---|---|---|
| 1 | Claimant | Enter the incident type, date, and description. Select **Submit claim**. | A Claim ID appears with status `SUBMITTED`. |
| 2 | Officer | Select **Refresh**, open the claim under **Incoming queue**, and select **Pick up claim**. | The claim moves to **Assigned to you** with status `IN_REVIEW`. |
| 3 | Officer | Enter a request for more details and select **Request information**. | The claim moves to `NEEDS_INFO`. |
| 4 | Claimant | Select **Refresh**, open the claim, and select **Send response** after entering the requested details. | The claim returns to `IN_REVIEW`. |
| 5 | Officer | Select **Refresh**, choose **Approve** or **Reject**, enter a reason, and select **Record decision**. | The claim reaches `APPROVED` or `REJECTED`. |
| 6 | Claimant | Select **Refresh** and view the claim. | The final decision and reason appear. |

Submit a new claim to demonstrate the other outcome.

## 7. Test the REST API in Postman

Import `postman/claims-workflow.postman_collection.json` and select **Run collection**. The submit request saves the response `id` as `claimId` for later requests. The collection uses the local demo credentials.

| Step | Request | User | Expected result |
|---|---|---|---|
| Submit | `POST /api/claims` | Claimant | `201 Created`, Claim ID, `SUBMITTED` |
| Incoming work | `GET /api/claims/queue` | Officer | `200 OK`, submitted claims |
| Pick up | `POST /api/claims/{id}/pickup` | Officer | `200 OK`, `IN_REVIEW` |
| Request information | `POST /api/claims/{id}/request-info` | Officer | `200 OK`, `NEEDS_INFO` |
| Track | `GET /api/claims/{id}` | Claimant | `200 OK`, `NEEDS_INFO` |
| Respond | `POST /api/claims/{id}/respond` | Claimant | `200 OK`, `IN_REVIEW` |
| Decide | `POST /api/claims/{id}/decision` | Officer | `200 OK`, `APPROVED` or `REJECTED` |
| Read decision | `GET /api/claims/{id}` | Claimant | `200 OK`, final status and decision reason |

The collection defaults to `APPROVED`. To test rejection, set the collection variable `expectedDecision` to `REJECTED`, save, and run the collection again. Each run creates a new claim.

Claimants can also list their claims at `GET /api/claims/mine`. Officers can list assigned claims at `GET /api/claims/assigned`.

## 8. Run automated checks

From the project root, run:

```powershell
mvn test
```

You can also run `ClaimWorkflowTest` as a JUnit test in STS. The integration tests use H2 and exercise the HTTP API, access checks, and database-backed status transitions. Run the browser or Postman workflow with MySQL configured to check the actual MySQL environment.

## 9. Architecture and scope

- **One Spring Boot service.** The controller handles HTTP and request validation. The service enforces ownership and status transitions. The repository handles persistence. A single service keeps the main workflow easy to run locally.
- **Concurrent updates.** JPA optimistic locking prevents two concurrent updates from silently overwriting each other. For example, only one officer can successfully pick up a submitted claim. A conflicting update or an invalid status transition returns `409 Conflict`.
- **REST and Kafka.** The current project uses REST for requests that need an immediate answer, such as creating a claim, reading its status, and recording a decision. Kafka integration is pending. The proposed design saves the decision and a `ClaimDecided` outbox record in one MySQL transaction. A background publisher then sends the event to Kafka for notification processing.
- **Demo scope.** The app uses local demo accounts, text-only evidence, one information request per claim, and manual refresh between tabs. The officer workspace shows incoming and assigned claims. Team performance metrics, liability reporting, and settlement payments are outside this version.

