# BillBuster: Smart Bill Analyzer

One Java project: Spring Boot 3 + MySQL + JWT login, with the website built in.
Open **http://localhost:8080** after starting it, create an account, and click **Load sample bills**.

| Member | Part | Where it is |
|---|---|---|
| 1 | Website (dashboard, scanner, history, alerts, meters) | `src/main/resources/static/` (HTML, CSS, JavaScript, Chart.js) |
| 2 | Backend: login, APIs, database | `controller`, `service`, `model`, `repository`, `security` |
| 3 | OCR and bill scanning (Tesseract + PDF reading) | `integration/ocr/` |
| 4 | Prediction and spike detection | `integration/TrendPredictor.java`, `AverageSpikeDetector.java`, `service/DashboardService.java` |

Every number on the website (cards, charts, badges, history) comes from `GET /api/dashboard`, which works out
all percentages and SPIKE/NORMAL statuses from the same bills with the same rule, so they always agree.

## 1. Run it (first time)

You need **Java 17+** and an IDE (IntelliJ IDEA Community is easiest). **No MySQL needed to start.**

1. Open the `billbuster-backend` folder in IntelliJ, wait for Maven to download everything, then run `BillBusterApplication`.
   (Or in a terminal: `mvn spring-boot:run`.)
2. Open **http://localhost:8080** for the website, or **http://localhost:8080/swagger-ui.html** to try every API.

By default it uses **H2**, a built-in database saved in the `data/` folder. See the tables at
http://localhost:8080/h2-console (JDBC URL `jdbc:h2:file:./data/billbuster`, user `sa`, empty password).
Tables are created automatically from the entity classes (`ddl-auto=update`).

### Switching to MySQL later
1. Install MySQL 8 and run `CREATE DATABASE billbuster;`
2. Put your password in `application-mysql.properties`.
3. In `application.properties`, uncomment `spring.profiles.active=mysql`.

No Java code changes are needed.

## Set up OCR (reading photos of bills)

Digital PDF bills (downloaded from BESCOM/BWSSB) are read without any setup. For **photos and scanned PDFs**:

1. Download `eng.traineddata` from https://github.com/tesseract-ocr/tessdata_fast (click the file, then the download button).
2. Put it in a folder named `tessdata` inside `billbuster-backend` (next to `pom.xml`).
3. Restart the app.

On Windows the Tesseract library comes inside the Tess4J dependency, so nothing else needs installing.
Without the file, uploads still work: the fields are left empty for the user to fill in.
Check the reading rules with `mvn test` (BillTextParserTest).

## 2. Try the API in 1 minute (Swagger or Postman)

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

**Member 3 (OCR):** `TesseractBillExtractor` reads the text (PDF text directly, or Tesseract OCR for photos) and
`BillTextParser` finds units, amount, meter readings, bill month, due date and consumer number with regular
expressions. Add patterns there if your bills use other labels, and a test case in `BillTextParserTest`.

**Member 4 (AI & Analytics):** `TrendPredictor` averages a weighted 3-month moving average with a linear
regression over the last 6 months (see the comments for the maths, and `TrendPredictorTest`).
A bill is a spike when its units are `spike-factor` × (average of the 3 bills before it) or more.

## 5. Project structure

```
src/main/resources/static   the website: index.html (login), app.html + js/app.js (dashboard and pages),
                            js/mascots.js (our own SVG mascots), css/app.css, js/vendor/chart.umd.min.js
com.billbuster
├── controller    REST endpoints (Auth, Connection, Bill, Insight)
├── service       business logic, smart checks, scheduler, demo data
├── integration   OCR (ocr/), prediction and spike detection, with their contracts
├── model         JPA entities: User, UtilityConnection, Bill, Alert, Prediction
├── repository    Spring Data repositories
├── security      JWT creation/checking, security config, current user
├── dto           request/response records
└── exception     ApiException + global error handler
```

## 6. Settings (application.properties)

- `billbuster.free-units-limit=200`: Gruha Jyothi free units per month
- `billbuster.spike-factor=1.3`: alert when usage is 30% above the recent average
- `billbuster.ocr.tessdata-path=tessdata`: folder with `eng.traineddata` for OCR
- MySQL settings can also come from the environment: `DB_URL`, `DB_USER`, `DB_PASSWORD`
- `billbuster.jwt.secret`: change before demo day (32+ characters)
- Due-date reminders run every day at 9:00 AM India time (`ReminderScheduler`)

Sample data amounts use a flat demo rate, not the real BESCOM tariff.

## 7. Credits

Chart.js (MIT licence) is included in `static/js/vendor`. Fonts: Baloo 2 and Nunito (SIL Open Font Licence).
The mascots are original drawings made for BillBuster.

## 8. Deploy online (free)

The website and API run on **Render** (Docker, free plan); the data lives in **TiDB Cloud Starter**,
a free MySQL-compatible database. The `Dockerfile` builds the app and installs Tesseract, and
`application-prod.properties` reads every secret from environment variables.

1. **Database:** sign up at tidbcloud.com, create a **Starter** cluster, click **Connect**, choose
   *Java / JDBC*, and note the host, user and password (generate a password if asked).
2. **Website:** at render.com choose **New → Web Service**, connect the GitHub repo, set
   **Root Directory** to `billbuster-backend`, **Language/Runtime** to `Docker`, plan **Free**.
3. Add these **Environment Variables** on Render:

   | Key | Value |
   |---|---|
   | `DB_URL` | `jdbc:mysql://<host>:4000/billbuster?sslMode=VERIFY_IDENTITY&enabledTLSProtocols=TLSv1.2,TLSv1.3&createDatabaseIfNotExist=true` |
   | `DB_USER` | the user from TiDB (looks like `xxxx.root`) |
   | `DB_PASSWORD` | the TiDB password |
   | `JWT_SECRET` | any long random text, 32+ characters |

4. **Deploy.** The first build takes about 5–10 minutes. Open the `https://...onrender.com` address,
   create an account and click **Load sample bills**.

The free Render plan sleeps after 15 minutes without visitors; the first visit after that takes
about a minute. Open the site a few minutes before a demo.
