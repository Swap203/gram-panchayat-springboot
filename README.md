# Gram Panchayat Portal – Spring Boot edition (ग्रामपंचायत पोर्टल)

The same website as the PHP edition, built on **Java 17 + Spring Boot 3.3**: Thymeleaf, Spring Security, Spring Data JPA, MySQL (or embedded H2 for a quick demo), ZXing for QR codes and jsoup for HTML sanitising.

## Features
* **Bilingual public website (Marathi by default, English toggle).** Pages: Home, About Village, Gram Panchayat, Gallery (photos, videos, YouTube), Events (with calendar), Notices & News, Schemes, Development Works, Public Documents, Advertisement Board, Birthday Board, Contact/Complaints, Search.
* **Online certificate services.** 14 certificate types pre-loaded, each with its own form fields, required documents, fee, processing time and authority, plus Marathi and English templates. Citizens upload PDF/JPG/PNG files, which are checked by file signature and stored outside the web root.
* **Workflow with roles.** *Operator/Clerk* verifies and requests documents. *Approving Officer* approves or rejects, then generates or cancels certificates. *Administrator* can do everything. A certificate can be generated **only after approval**.
* **Certificates.** Each gets a unique number (`{GP}/{CODE}/{YEAR}/{SEQ}`) and a verification code with a QR code. They print on A4 (use the browser's Save-as-PDF). Anyone can check one at the public `/verify` page. Citizen download is optional and off by default.
* **Manual certificates.** Admin → *Manual Certificate*, for Approving Officers and Admins. Staff fill the form at the office and choose Marathi, English or Both; with Both, each text field has a Marathi box and an English box. They preview and edit the wording, then issue with the normal number, QR code and verification. "Both" prints a Marathi page and an English page.
* **Admin panel.** Dashboard and charts, application filters, a document viewer, reports with CSV export (UTF-8 BOM, so Excel shows Marathi correctly), a complaints inbox, staff users, and a JSON data backup.
* **Theme & Layout editor.** 7 colour presets or custom colours, 5 Devanagari fonts, 3 header styles, slider/split/compact banner, boxed/full width, card style, corner radius, light/dark footer, and drag-and-drop ordering plus show/hide for 14 home page sections.
* **Generic content engine.** Every website section is described once in `ContentRegistry.java`. Add a field there and it appears in the admin form automatically.
* **Security.** BCrypt passwords, CSRF on all forms, login throttling (8 failures → 15 min block), forced password change on first login, role-based URL and method security, sanitised HTML, and Aadhaar stored masked (last 4 digits only) only when marked legally required.

## Run locally (demo, no database server needed)
```bash
mvn spring-boot:run
# http://localhost:8080   admin: http://localhost:8080/admin  (admin / Admin@12345 – you must change it on first login)
```
Data goes to `./data/` (H2 database + uploads). Demo content is seeded on first start.

## Production (MySQL)
```sql
CREATE DATABASE gram_panchayat CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'gp_user'@'localhost' IDENTIFIED BY 'strong-password';
GRANT ALL ON gram_panchayat.* TO 'gp_user'@'localhost';
```
```bash
mvn -DskipTests package
java -jar target/gram-panchayat-portal.jar --spring.profiles.active=prod
```
Configure with environment variables (see `deploy/app.env.example`): `DB_URL`, `DB_USER`, `DB_PASS`, `UPLOAD_DIR`, `PRIVATE_DIR`, `APP_URL` (used in certificate QR codes), `ADMIN_PASSWORD`, `VILLAGE_MR`, `VILLAGE_EN`, `SEED_DEMO`, `SMS_ENABLED`, `SMS_URL`.
Tables are created automatically on first start (`ddl-auto=update`).

* **systemd:** `deploy/gram-panchayat.service`
* **Nginx + HTTPS:** `deploy/nginx.conf`, then `certbot --nginx`
* **Backups:** `deploy/backup.sh` (mysqldump + uploads, 30-day retention), plus Admin → Dashboard → *Download data backup*.

## Docker
```bash
cp .env.example .env     # set passwords, village name
docker compose up -d --build
```

## Tests
`mvn test` boots the app on in-memory H2, seeds data and checks that every public page renders in Marathi and English, that admin pages require login, and that role restrictions work.

## Customising
| What | Where |
|---|---|
| Public website text (Marathi/English) | `src/main/resources/messages_mr.properties`, `messages_en.properties` |
| Certificate types, templates & form fields | Admin → *Certificate Types & Templates* (initial set in `src/main/resources/seed/base.json`) |
| Categories (gallery, events, ads…) | `service/Catalog.java` |
| Admin content forms | `service/ContentRegistry.java` |
| Colours, fonts, layout, home sections | Admin → *Theme & Layout* |
| SMS gateway | `app.sms.enabled=true`, `app.sms.url=https://…?to={mobile}&text={message}` |

## Finalise with the Gram Panchayat
* Which certificates the GP is legally allowed to issue. Unpublish the rest and replace the sample templates with the official formats.
* Who the approving officers are. Their designation is printed on the certificate.
* Whether online certificate download is permitted (Settings).
* Consent for the birthday board. A consent tick is required for each entry.
