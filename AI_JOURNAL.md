# AI working journal

## Backend milestone

- **Request to AI:** Create a Spring Boot and MySQL backend, importable in STS, with step-by-step Postman verification for claim submission, pickup, evidence request, response, approval, and rejection.
- **Requirements I gave AI:** Spring Boot, MySQL, and backend-first delivery.
- **AI-generated choices carried into the project:** One Java 17 service, UUID claim IDs, local Basic Auth demo accounts, and one text evidence exchange per claim. The claim detail endpoint exposes the final decision. A single service made it possible to test the workflow in one application.
- **Design question checked by AI:** What happens if two officers try to take the same claim? A JPA version field protects concurrent updates, and a conflicting update returns HTTP 409. The automated test exercises a second sequential pickup. A simultaneous pickup test is still pending.
- **Scope for this milestone:** Use REST for the whole workflow so it can be exercised in Postman. Angular followed in the next milestone.
- **Verification reported by AI:** JDK 17 `mvn clean verify` passed both API integration tests. The packaged app started against MySQL 8.4.7. A direct HTTP smoke test replayed all eight Postman requests for approval and rejection and checked the returned statuses.

## Angular integration milestone

- **Request to AI:** Create an Angular 18 app connected to the existing Spring Boot and MySQL backend, with a step-by-step local guide.
- **AI-generated choices carried into the project:** One standalone Angular app serves both roles. Each tab keeps its Basic Auth credentials in memory. The local Angular proxy reuses the existing API contract.
- **Design question checked by AI:** Can choosing a role in the UI grant access? The first protected list request checks the demo credentials and requested workspace against Spring Security.
- **Scope choice:** Use manual refresh so both tabs can read the latest persisted status. The officer workspace shows the incoming queue and assigned claims using the existing APIs.
- **Verification reported by AI:** The frontend built with Node.js 22. A Chromium test used two tabs against Spring Boot and MySQL 8.4.7 to complete approval and rejection and check that the claimant saw each decision and reason.

## Kafka design discussion

- **Request to AI:** Explain the REST and Kafka boundary, then add Kafka to the claims workflow.
- **AI proposal:** Keep submission, status reads, and officer actions on REST because users need immediate confirmation. For decision notifications, save an outbox record with the claim update in the same MySQL transaction and publish a `ClaimDecided` event to Kafka afterward.
- **Trade-off discussed:** A broker outage can delay event delivery while the committed decision remains visible through REST. If the publisher crashes after Kafka acknowledges the event but before MySQL records publication, the same event may be delivered again. A real notification consumer would need to handle duplicate event IDs.
- **Implementation and verification status:** AI supplied example publisher, consumer, and outbox code in chat. The downloadable project still uses REST only. Kafka integration and broker-outage verification remain pending.
