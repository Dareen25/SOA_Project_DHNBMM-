# MediBook-22: Clinic Appointment System

Booking and billing system for a private clinic, built with a service-oriented architecture:
one Java JSP web application and five Python Flask microservices that talk through REST APIs with JSON.

**Course:** IS434 Service-Oriented Architecture
**Team number (T):** 22
**Database approach:** `mysql-connector-python` with hand-written, parameterized SQL (the official approach, not the Lab 08 SQLAlchemy approach).

---

## Contents

1. [Team](#1-team)
2. [Features](#2-features)
3. [Architecture](#3-architecture)
4. [Team parameters](#4-team-parameters)
5. [Project structure](#5-project-structure)
6. [Setup and run](#6-setup-and-run)
7. [API reference](#7-api-reference)
8. [Billing calculation](#8-billing-calculation)
9. [Main flows](#9-main-flows)
10. [Error handling](#10-error-handling)
11. [Web pages](#11-web-pages)
12. [Testing](#12-testing)
13. [Troubleshooting](#13-troubleshooting)

---

## 1. Team

| # | Name | ID | Responsibility |
|---|------|----|----------------|
| 1 | Nourhan Ahmed | 20231194 | Web app: shared `ApiClient`, register, login, book, confirmation, my-appointments, doctor (F1), error pages, session |
| 2 | Malak Sabry | 20230531 | Doctor & Schedule Service, `index.jsp`, `slots.jsp` |
| 3 | Habiba Osama | 20231045 | Patient Service; Appointment: cancel, complete, list by patient |
| 4 | Menna Samir | 20220346 | Appointment: book, compensation, get one, reschedule (F2), list by doctor and date (F1); database scripts |
| 5 | Bassant Ahmed | 20230094 | Billing Service |
| 6 | Dareen Elsayed | 20231052 | Notification Service, Postman collection, README |

## 2. Features

- Patient registration and login (passwords stored hashed)
- Browse doctors, filter by specialty, see available slots
- Price breakdown with loyalty discount and insurance coverage before booking
- Book, cancel and complete appointments
- Safe slot reservation: two patients cannot book the same slot
- Compensation when billing fails during booking
- Simulated email and SMS notifications, printed to the console and logged in the database
- Doctor dashboard (F1)
- Reschedule an appointment (F2, optional bonus)

## 3. Architecture

| Part | Technology | Port | Owns tables |
|------|------------|------|-------------|
| Web app (UI + API gateway) | JSP, Jakarta Servlets, Tomcat 10.x, `HttpClient` | 8080 | none |
| Appointment Service | Python / Flask | 5001 | `appointments` |
| Doctor & Schedule Service | Python / Flask | 5002 | `doctors`, `slots` |
| Billing Service | Python / Flask | 5003 | `insurance_plans`, `invoices` |
| Patient Service | Python / Flask | 5004 | `patients` |
| Notification Service | Python / Flask | 5005 | `notification_log` |
| Database | MySQL / MariaDB, database `clinic_system` | 3306 | |

### Who calls whom

| Caller | Calls |
|--------|-------|
| Web app | Appointment, Doctor, Billing, Patient |
| Appointment | Patient, Doctor, Billing, Notification |
| Billing | Doctor, Patient |
| Patient | Billing, Appointment |
| Notification | Appointment, Patient, Doctor, Billing |
| Doctor & Schedule | none |

**Rules:** each service runs SQL only on its own tables, and calls between services use `timeout=3`.

## 4. Team parameters

| Parameter | Formula | Value |
|-----------|---------|-------|
| Clinic name | MediBook-T | **MediBook-22** |
| Booking fee (never covered by insurance) | 20 + T | **42.00 EGP** |
| Loyalty threshold (completed visits) | 3 + (T mod 3) | **4** |
| Loyalty discount | fixed | **10%** |

T is kept in one constant in each service's `config.py` and in the web app.

## 5. Project structure

The GitHub repository is **SOA_Project_DHNBMM-**. The Java web app (Maven-style project) and the
Python services live in the same repository.

```
SOA_Project_DHNBMM-/
├── README.md
├── pom.xml
├── database/
│   ├── schema.sql
│   └── sample_data.sql
├── services/
│   ├── appointment/     app.py, config.py, helpers.py, requirements.txt
│   ├── doctor/          app.py, config.py, requirements.txt
│   ├── billing/         app.py, config.py, requirements.txt
│   ├── patient/         app.py, config.py, requirements.txt
│   └── notification/    app.py, config.py, requirements.txt
├── src/main/                         JSP / Servlet web app
│   ├── java/com/example/medibook/    servlets, AuthFilter, ApiClient, Html
│   ├── resources/config.properties   service URLs and team number
│   └── webapp/
│       ├── css/style.css
│       └── WEB-INF/                  JSP pages and web.xml
└── postman/
    └── medibook-22.postman_collection.json
```

`target/` (compiled classes) and `__pycache__/` are generated files and are not committed.

## 6. Setup and run

### 6.0 Quick start (Windows + XAMPP)

For people who have already installed everything. Details are in the sections below.

1. Open the **XAMPP Control Panel** and start **MySQL** (and **Apache**, which is only needed to open phpMyAdmin).
2. Open http://localhost/phpmyadmin and import `database/schema.sql`, then `database/sample_data.sql` (see 6.3).
3. In the project folder, create and activate the virtual environment, then install the libraries (see 6.5).
4. Open **five terminals** in the project folder. In **each** terminal activate the virtual environment, then start one service (see 6.6). Start them in this order: doctor, billing, patient, notification, appointment.
5. Check every service at `/health` (see 6.7). Each must answer `"status": "UP"`.
6. Create the test patients (see 6.9), then run the web app on Tomcat (see 6.8).

### 6.1 Requirements

- Python 3.8 or newer
- MySQL 8.0, or the MariaDB that comes with XAMPP (the schema works on both)
- XAMPP (optional, an easy way to run MySQL and phpMyAdmin on Windows)
- JDK 11 or newer (17 recommended) and Apache Tomcat 10.x
- Postman
- Git

### 6.2 Get the code

```bash
git clone <repository-url>
cd SOA_Project_DHNBMM-
```

### 6.3 Database

The services need MySQL running on port 3306 before they start.

**Option A: XAMPP and phpMyAdmin (recommended on Windows)**

1. Start **MySQL** (and **Apache**) in the XAMPP Control Panel.
2. Open http://localhost/phpmyadmin (the XAMPP `root` user has an empty password by default).
3. Click the **Import** tab, choose `database/schema.sql`, and click **Import**. This creates the database `clinic_system` and all tables.
4. In the left sidebar click **clinic_system**, open the **Import** tab, choose `database/sample_data.sql`, and click **Import**. This adds 5 doctors, 20 slots and 3 insurance plans.
5. Open the **SQL** tab and create the limited user (skip it if `schema.sql` already does it):

```sql
CREATE USER 'clinic_user'@'localhost' IDENTIFIED BY 'user';
GRANT SELECT, INSERT, UPDATE ON clinic_system.* TO 'clinic_user'@'localhost';
FLUSH PRIVILEGES;
```

If the user already exists with another password:

```sql
ALTER USER 'clinic_user'@'localhost' IDENTIFIED BY 'user';
```

**Option B: command line**

Open MySQL as `root` from the project folder. With XAMPP the client is `C:\xampp\mysql\bin\mysql.exe` and `root` has no password, so use `mysql -u root`. With a standalone MySQL use `mysql -u root -p`.

```sql
SOURCE database/schema.sql;
SOURCE database/sample_data.sql;
```

Then create the limited user as shown above. You can also open and run both files in MySQL Workbench.

**Check:** in phpMyAdmin the database `clinic_system` must show 7 tables (`doctors`, `slots`, `patients`, `appointments`, `insurance_plans`, `invoices`, `notification_log`), with 5 rows in `doctors`, 20 in `slots` and 3 in `insurance_plans`.

### 6.4 Database settings

Defaults are in each service's `config.py`. These environment variables override them
in services that read them:

| Variable | Default |
|----------|---------|
| `DB_HOST` | `localhost` |
| `DB_PORT` | `3306` |
| `DB_USER` | `clinic_user` |
| `DB_PASSWORD` | `user` |
| `DB_NAME` | `clinic_system` |

### 6.5 Install Python libraries

Create one virtual environment in the project root:

```bash
python -m venv venv
```

Activate it:

```bash
# Windows (PowerShell)
.\venv\Scripts\Activate.ps1

# Windows (CMD)
venv\Scripts\activate.bat

# Linux / macOS
source venv/bin/activate
```

If PowerShell says that running scripts is disabled, run this once in that terminal and activate again:

```powershell
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass
```

When the environment is active, the prompt starts with `(venv)`.

Install the requirements (once):

```bash
pip install -r services/doctor/requirements.txt
pip install -r services/billing/requirements.txt
pip install -r services/patient/requirements.txt
pip install -r services/notification/requirements.txt
pip install -r services/appointment/requirements.txt
```

### 6.6 Run the services

Open **five terminals**, all in the project root. **In every terminal activate the virtual
environment first** (a new terminal does not inherit it), then run one service per terminal.
Start MySQL before the services, and keep all five terminals open while you work.

| Terminal | Commands | Port |
|----------|----------|------|
| 1 | `cd services/doctor` then `python app.py` | 5002 |
| 2 | `cd services/billing` then `python app.py` | 5003 |
| 3 | `cd services/patient` then `python app.py` | 5004 |
| 4 | `cd services/notification` then `python app.py` | 5005 |
| 5 | `cd services/appointment` then `python app.py` | 5001 |

In Windows PowerShell 5, run `cd` and `python app.py` as two separate commands (`&&` does not work).

Each service prints a line like `Running on http://127.0.0.1:5002` when it is ready.
The Notification Service terminal is also where the simulated EMAIL and SMS messages appear.
To stop a service press `Ctrl + C` in its terminal.

### 6.7 Check health

Open each URL in the browser (or add `/health` to the address printed in each terminal):

| URL | Expected |
|-----|----------|
| http://localhost:5001/health | `{"service": "appointment", "status": "UP"}` |
| http://localhost:5002/health | `{"service": "doctor", "status": "UP"}` |
| http://localhost:5003/health | `{"service": "billing", "status": "UP"}` |
| http://localhost:5004/health | `{"service": "patient", "status": "UP"}` |
| http://localhost:5005/health | `{"service": "notification", "status": "UP"}` |

Also check that the data is there: http://localhost:5002/api/doctors must list 5 doctors.

### 6.8 Run the web app

1. Open the repository folder `SOA_Project_DHNBMM-` as a Java web project in your IDE (IntelliJ, NetBeans or Eclipse). The Java code is in `src/main/java`.
2. Check the service URLs in `src/main/resources/config.properties`.
3. Build the project and deploy it to Tomcat 10.x on port 8080.
4. Open `http://localhost:8080/<context-path>/` in the browser and log in.

### 6.9 Create test patients

Patients are created through the API (not with SQL) so that passwords are hashed.
The Billing and Patient services must be running (register checks the insurance plan with Billing).
Create at least three: no insurance, `BASIC` and `GOLD`.

`POST http://localhost:5004/api/patients/register`

```json
{
  "name": "Sara Ali",
  "email": "sara@example.com",
  "phone": "01098765432",
  "password": "secret123",
  "insurance_plan_code": "GOLD"
}
```

Omit `insurance_plan_code` for a patient without insurance.

## 7. API reference

Every service also has `GET /health`.

### 7.1 Doctor & Schedule (5002)

| Method | Path | Description | Errors |
|--------|------|-------------|--------|
| GET | `/api/doctors?specialty=ENT` | List doctors (`specialty` optional) | |
| GET | `/api/doctors/{doctor_id}` | One doctor | 404 |
| GET | `/api/doctors/{doctor_id}/slots?date=2026-12-27` | Available slots (`date` optional) | 404 |
| GET | `/api/slots/{slot_id}` | One slot with status | 404 |
| PUT | `/api/slots/{slot_id}/reserve` | Mark slot BOOKED | 404, 409 `SLOT_NOT_AVAILABLE` |
| PUT | `/api/slots/{slot_id}/release` | Mark slot AVAILABLE | 404, 409 `INVALID_STATUS` |

### 7.2 Patient (5004)

| Method | Path | Description | Errors |
|--------|------|-------------|--------|
| POST | `/api/patients/register` | Create account (201) | 400, 409 `EMAIL_EXISTS`, 503 |
| POST | `/api/patients/login` | Log in | 400, 401 `INVALID_CREDENTIALS` |
| GET | `/api/patients/{patient_id}` | Profile | 404 |
| GET | `/api/patients/{patient_id}/appointments` | Profile and appointments | 404, 503 |
| PUT | `/api/patients/{patient_id}/visits` | Add one completed visit (called by the Appointment Service only) | 404 |

Register validation: name not empty, email contains `@`, phone is 11 digits starting with `01`,
password at least 6 characters, insurance plan must exist (400 if not). The password hash is never returned.

### 7.3 Billing (5003)

| Method | Path | Description | Errors |
|--------|------|-------------|--------|
| GET | `/api/billing/plans/{plan_code}` | One insurance plan | 404 |
| POST | `/api/billing/quote` | Price breakdown, saves nothing | 400, 404, 503 |
| POST | `/api/billing/invoices` | Calculate and save an invoice (201) | 400, 404, 409, 503 |
| GET | `/api/billing/invoices/{appointment_id}` | Get an invoice | 404 |
| PUT | `/api/billing/invoices/{appointment_id}/cancel` | Cancel an invoice | 404, 409 |

Quote body:

```json
{"patient_id": 3, "doctor_id": 1}
```

Invoice body:

```json
{"appointment_id": 15, "patient_id": 3, "doctor_id": 1}
```

### 7.4 Appointment (5001)

| Method | Path | Description | Errors |
|--------|------|-------------|--------|
| POST | `/api/appointments/book` | Book an appointment (201) | 400, 404, 409, 503 |
| GET | `/api/appointments/{appointment_id}` | One appointment | 404 |
| GET | `/api/appointments?patient_id=3` | Patient's appointments, newest first | 400 |
| GET | `/api/appointments?doctor_id=1&date=2026-12-27` | Doctor's appointments on a date (F1) | 400 |
| PUT | `/api/appointments/{appointment_id}/cancel` | Cancel | 404, 409 `INVALID_STATUS` |
| PUT | `/api/appointments/{appointment_id}/complete` | Mark completed | 404, 409 `INVALID_STATUS` |
| PUT | `/api/appointments/{appointment_id}/reschedule` | Move to `new_slot_id` (F2) | 400, 404, 409, 503 |

Book body:

```json
{"patient_id": 3, "doctor_id": 1, "slot_id": 2, "reason": "Checkup"}
```

Book response (201):

```json
{
  "appointment_id": 15,
  "status": "CONFIRMED",
  "doctor": {"doctor_id": 1, "name": "Dr. Mona Khaled", "room": "A-101"},
  "slot": {"slot_id": 2, "slot_date": "2026-12-27", "start_time": "10:30"},
  "invoice": {"total": 150.00, "insurance_covered": 432.00, "booking_fee": 42.00},
  "notification": "SENT"
}
```

### 7.5 Notification (5005)

| Method | Path | Description | Errors |
|--------|------|-------------|--------|
| POST | `/api/notifications/send` | Send email and SMS, returns 201 `{"logged": 2}` | 400, 404, 503 |
| GET | `/api/notifications?patient_id=3` | Patient's messages, newest first | 400 |

Send body (`type`: `CONFIRMED`, `CANCELLED`, `COMPLETED` or `RESCHEDULED`):

```json
{"appointment_id": 15, "type": "CONFIRMED"}
```

Example console output for a confirmed booking:

```
EMAIL TO: sara@example.com
Subject: [MediBook-22] Appointment #15 confirmed
Body: Dear Sara, your appointment with Dr. Mona Khaled is on 2026-12-27 at 10:30, room A-101. Amount due: 150.00 EGP.
SMS TO: 01098765432 | MediBook-22: Appt #15 confirmed 2026-12-27 10:30. Pay 150.00 EGP.
```

## 8. Billing calculation

| Step | Rule |
|------|------|
| 1 | `fee` = doctor's consultation fee |
| 2 | `loyalty_discount` = 10% of fee if completed visits ≥ 4, otherwise 0 |
| 3 | `after_discount` = fee − loyalty_discount |
| 4 | `insurance_covered` = after_discount × coverage %, up to the plan maximum (0 without a plan) |
| 5 | `booking_fee` = 42.00 |
| 6 | `total` = after_discount − insurance_covered + booking_fee |

Money is calculated with `Decimal` and rounded to 2 decimals.

### Insurance plans

| Code | Name | Coverage | Maximum per visit |
|------|------|----------|-------------------|
| BASIC | Basic Health | 50% | 200.00 |
| GOLD | Gold Care | 80% | 500.00 |
| STAFF | University Staff | 100% | 300.00 |

### Examples

| Fee | Visits | Plan | Discount | Covered | Total |
|-----|--------|------|----------|---------|-------|
| 600 | 5 | GOLD | 60 | 432 | **150.00** |
| 350 | 0 | BASIC | 0 | 175 | **217.00** |
| 600 | 0 | BASIC | 0 | 200 | **442.00** |
| 600 | 0 | STAFF | 0 | 300 | **342.00** |
| 600 | 0 | none | 0 | 0 | **642.00** |

## 9. Main flows

### Book

1. Validate the body (400).
2. Check the patient exists (404).
3. Check the slot exists (404) and belongs to the doctor (400).
4. Reserve the slot (409 if already booked).
5. Save the appointment as `CONFIRMED`.
6. Create the invoice. **If this fails:** release the slot, set the appointment to `CANCELLED`, return 503.
7. Send the notification. If this fails, the booking still succeeds with `"notification": "FAILED"`.
8. Return 201.

### Cancel

1. Load the appointment (404; 409 if not `CONFIRMED`).
2. Set it to `CANCELLED`.
3. Release the slot.
4. Cancel the invoice.
5. Send the notification (a failure here does not stop the cancellation).
6. Return 200.

### Complete

1. Load the appointment (404; 409 if not `CONFIRMED`).
2. Set it to `COMPLETED`.
3. Add one completed visit to the patient.
4. Send the notification.
5. Return 200.

### Reschedule (F2)

Reserve the new slot, release the old one, update the appointment, then notify.
Same doctor only (400 otherwise), `CONFIRMED` appointments only (409 otherwise).
The invoice does not change.

## 10. Error handling

Every error uses the same format:

```json
{"error": {"code": "SLOT_NOT_AVAILABLE", "message": "Slot 12 is already booked"}}
```

| Status | Code | When |
|--------|------|------|
| 400 | `VALIDATION_ERROR` | Missing or invalid input |
| 401 | `INVALID_CREDENTIALS` | Wrong email or password |
| 404 | `NOT_FOUND` | ID not found |
| 409 | `SLOT_NOT_AVAILABLE`, `EMAIL_EXISTS`, `INVALID_STATUS` | Conflict with current state |
| 503 | `SERVICE_UNAVAILABLE` | A required service is down or timed out |

Services never answer with an HTML error page.

## 11. Web pages

| Page | Purpose |
|------|---------|
| `register.jsp` | Create an account and choose an insurance plan |
| `login.jsp` | Log in |
| `index.jsp` | Doctors list with specialty filter |
| `slots.jsp` | Available slots for a doctor |
| `book.jsp` | Booking summary and price breakdown |
| `confirmation.jsp` | Booking result |
| `my-appointments.jsp` | Appointments list with cancel |
| `doctor.jsp` | Doctor dashboard (F1) |
| `error.jsp` | Friendly error messages |

JSP pages never call Flask directly: every call goes through a Servlet. Pages other than
login and register require a session (checked by `AuthFilter`).

| Class (`com.example.medibook`) | Purpose |
|--------------------------------|---------|
| `ApiClient` | Shared `HttpClient` wrapper: builds JSON, checks the HTTP status, handles services that are down |
| `AuthFilter` | Redirects to login when there is no session |
| `RegisterServlet`, `LoginServlet`, `LogoutServlet` | Register, log in (stores `patient_id` in the session), log out |
| `DoctorServlet`, `SlotServlet` | Doctors list and available slots |
| `QuoteServlet`, `BookServlet` | Price breakdown and booking |
| `MyAppointmentsServlet`, `CancelServlet` | Patient's appointments and cancel |
| `DoctorDashboardServlet` | Doctor dashboard (F1): list by date and mark completed |
| `Html` | Helper for HTML output |

## 12. Testing

1. Import `postman/medibook-22.postman_collection.json` into Postman.
2. Start MySQL and all five services.
3. Reset to a fresh fixture before a full run; the concurrency check requires slot 19 to be AVAILABLE and releases it after the race.
4. Run the automatic requests in collection order, including the error cases. The appointment scenarios verify cancellation/rebooking effects, invoice history, and completion visit counts.
5. Run `MANUAL` cases individually after stopping the named service. The Billing failure-compensation case needs `slot3Id` to be AVAILABLE.

| Scenario | Expected |
|----------|----------|
| Book an available slot | 201, invoice saved, 2 rows in `notification_log`, EMAIL and SMS in the Notification console |
| Book the same slot again | 409 `SLOT_NOT_AVAILABLE` |
| Stop Billing, then book | 503, slot stays available |
| Stop Notification, then book | 201 with `"notification": "FAILED"` |
| Cancel, then book the same slot | Succeeds; invoice remains readable as `CANCELLED` and the slot becomes `BOOKED` again |

## 13. Troubleshooting

| Problem | Solution |
|---------|----------|
| `ModuleNotFoundError` | Activate the virtual environment in this terminal and install the requirements |
| PowerShell: "running scripts is disabled" | `Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass`, then activate again |
| `Access denied for user 'clinic_user'` | Check the password in `config.py` or `DB_PASSWORD`, or run the `ALTER USER` command in 6.3 |
| `Unknown database 'clinic_system'` | Import `schema.sql` |
| `Can't connect to MySQL server` | Start MySQL in the XAMPP Control Panel (port 3306) |
| XAMPP MySQL will not start | Another MySQL is using port 3306: stop it or change the port |
| Port already in use | Find it with `netstat -ano \| findstr :5001`, then stop that process |
| Doctors list is empty | Import `sample_data.sql` into `clinic_system` |
| 503 `SERVICE_UNAVAILABLE` | Check `/health` on the services being called, and MySQL |
