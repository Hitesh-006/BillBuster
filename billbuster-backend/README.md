# BillBuster Backend (Member 2)

Spring Boot 3 + MySQL + JWT login. It handles users, bills, uploads, dashboard data, predictions and alerts.

## 1. Run it (first time)

You need **Java 17+** and an IDE (IntelliJ IDEA Community is easiest). **No MySQL needed to start.**

1. Open the `billbuster-backend` folder in IntelliJ, wait for Maven to download everything, then run `BillBusterApplication`.
   (Or in a terminal: `mvn spring-boot:run`.)
2. Open **http://localhost:8080/swagger-ui.html**. It shows every API and lets you try them in the browser.

By default it uses **H2**, a built-in database saved in the `data/` folder. See the tables at
http://localhost:8080/h2-console (JDBC URL `jdbc:h2:file:./data/billbuster`, user `sa`, empty password).
Tables are created automatically from the entity classes (`ddl-auto=update`).

### Switching to MySQL later
1. Install MySQL 8 and run `CREATE DATABASE billbuster;`
2. Put your password in `application-mysql.properties`.
3. In `application.properties`, uncomment `spring.profiles.active=mysql`.

No Java code changes are needed.

## 2. Try it in 1 minute (Swagger or Postman)

1. `POST /api/auth/register`
   ```json
   { "name": "Hitesh", "email": "hitesh@test.com", "password": "secret123", "city": "Bengaluru" }
   ```
   Copy the `token` from the response.
2. In Swagger click **Authorize** (in Postman: Authorization → Bearer Token) and paste the token.
3. `POST /api/demo/seed` adds 12 months of sample electricity and water bills.
4. `GET /api/dashboard` shows totals, chart data and free-units used.
5. `GET /api/alerts` shows the spike alert and free-limit alert the sample data triggers.
6. `GET /api/predictions/{connectionId}` predicts next month.

## 3. All APIs

Everything except `/api/auth/**` needs the header `Authorization: Bearer <token>`.

| Method | URL | What it does |
|---|---|---|
| POST | `/api/auth/register` | Create account, returns token |
| POST | `/api/auth/login` | Login, returns token |
| GET | `/api/connections` | My meters/accounts |
| POST | `/api/connections` | Add one: `{"type":"ELECTRICITY","provider":"BESCOM","consumerNumber":"123","nickname":"Home"}` |
| PUT / DELETE | `/api/connections/{id}` | Edit / delete (deletes its bills too) |
| GET | `/api/bills` or `/api/bills?connectionId=1` | List bills |
| GET | `/api/bills/{id}` | One bill |
| POST | `/api/bills` | Manual entry (see below) |
| POST | `/api/bills/upload` | form-data: `connectionId`, `file` (jpg/png/pdf, max 10 MB) |
| PUT / DELETE | `/api/bills/{id}` | Correct / delete a bill |
| GET | `/api/dashboard` | Home screen data |
| GET | `/api/predictions/{connectionId}` | Next month's units and amount |
| GET | `/api/alerts` | My alerts, newest first |
| PUT | `/api/alerts/{id}/read` | Mark one as read |
| PUT | `/api/alerts/read-all` | Mark all as read |
| POST | `/api/demo/seed` | Add sample data to my account |

Manual bill body (dates are `yyyy-MM-dd`):
```json
{ "connectionId": 1, "billMonth": "2026-11-01", "units": 168, "amount": 1210,
  "prevReading": 4520, "currReading": 4688, "dueDate": "2026-12-15" }
```

Upload response:
```json
{ "bill": { ... }, "needsReview": true, "missingFields": ["units", "amount"] }
```
If `needsReview` is true, the frontend shows a form so the user fills in the missing fields, then calls `PUT /api/bills/{id}`.

Errors always look like:
```json
{ "status": 400, "error": "Bad Request", "message": "units must be greater than or equal to 0", "time": "..." }
```

## 4. For teammates

**Member 1 (Frontend):** all JSON shapes are in `dto/Dtos.java`. Save the token after login (e.g. localStorage) and send it as `Authorization: Bearer <token>`. CORS already allows `http://localhost:5173`, `:3000` and `127.0.0.1:5500` (Live Server). Change `billbuster.frontend-url` if yours differs.

**Member 3 (OCR):** implement `integration/BillExtractor.java`:
```java
@Component @Primary
public class TesseractBillExtractor implements BillExtractor {
    public ExtractedBill extract(Path billFile) throws Exception { ... }
}
```
Return `null` for any field you can't read. Until then, `NoOpBillExtractor` is used and uploads are marked "needs review".

**Member 4 (AI & Analytics):** implement `UsagePredictor` and/or `SpikeDetector` the same way (`@Component @Primary`). The defaults are a weighted moving average and a "30% above recent average" check, so the app works before your version is ready.

## 5. Project structure

```
com.billbuster
├── controller    REST endpoints (Auth, Connection, Bill, Insight)
├── service       business logic, smart checks, scheduler, demo data
├── integration   contracts for Member 3 and 4 + default versions
├── model         JPA entities: User, UtilityConnection, Bill, Alert, Prediction
├── repository    Spring Data repositories
├── security      JWT creation/checking, security config, current user
├── dto           request/response records
└── exception     ApiException + global error handler
```

## 6. Settings (application.properties)

- `billbuster.free-units-limit=200`: Gruha Jyothi free units per month
- `billbuster.spike-factor=1.3`: alert when usage is 30% above the recent average
- `billbuster.jwt.secret`: change before demo day (32+ characters)
- Due-date reminders run every day at 9:00 AM India time (`ReminderScheduler`)

Sample data amounts use a flat demo rate, not the real BESCOM tariff.
