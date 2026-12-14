# MediBook-22: Clinic Appointment System

Booking and billing system for a private clinic, built with a service-oriented architecture:
one Java JSP web application and five Python Flask microservices that talk through REST APIs with JSON.

**Course:** IS434 Service-Oriented Architecture
**Team number (T):** 22
**Database approach:** `mysql-connector-python` with hand-written, parameterized SQL (the official approach).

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
| 3 | Habiba osama | 20231045 | Patient Service; Appointment: cancel, complete, list by patient |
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
- Simulated email and SMS notifications, logged in the database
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
| Database | MySQL 8.0, `clinic_system` | 3306 | |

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

```
medibook-22/
├── README.md
├── database/
│   ├── schema.sql
│   └── sample_data.sql
├── services/
│   ├── appointment/     app.py, config.py, helpers.py, requirements.txt
│   ├── doctor/          app.py, config.py, requirements.txt
│   ├── billing/         app.py, config.py, requirements.txt
│   ├── patient/         app.py, config.py, requirements.txt
│   └── notification/    app.py, config.py, requirements.txt
├── webapp/              JSP / Servlet project
└── postman/
    └── medibook-22.postman_collection.json
```

## 6. Setup and run

### 6.1 Requirements

- Python 3.8 or newer
- MySQL 8.0
- JDK and Apache Tomcat 10.x
- Postman
- Git

### 6.2 Get the code

```bash
git clone <repository-url>
cd medibook-22
```

### 6.3 Database

Open MySQL as `root` (command line, from the project folder):

```bash
mysql -u root -p
```

```sql
SOURCE database/schema.sql;
SOURCE database/sample_data.sql;
```

You can also open and run both files in MySQL Workbench.

Create the limited database user (skip if `schema.sql` already does it):

```sql
CREATE USER 'clinic_user'@'localhost' IDENTIFIED BY 'user';
GRANT SELECT, INSERT, UPDATE ON clinic_system.* TO 'clinic_user'@'localhost';
FLUSH PRIVILEGES;
```

If the user already exists with another password:

```sql
ALTER USER 'clinic_user'@'localhost' IDENTIFIED BY 'user';
```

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
venv\Scripts\Activate.ps1

# Windows (CMD)
venv\Scripts\activate.bat

# Linux / macOS
source venv/bin/activate
```

Install the requirements:

```bash
pip install -r services/appointment/requirements.txt
pip install -r services/doctor/requirements.txt
pip install -r services/billing/requirements.txt
pip install -r services/patient/requirements.txt
pip install -r services/notification/requirements.txt
```

### 6.6 Run the services

Open **five terminals**, activate the virtual environment in each, and run one service per terminal:

```bash
cd services/doctor        && python app.py   # 5002
cd services/billing       && python app.py   # 5003
cd services/patient       && python app.py   # 5004
cd services/notification  && python app.py   # 5005
cd services/appointment   && python app.py   # 5001
```

In Windows PowerShell 5, run `cd` and `python app.py` as two separate commands.

### 6.7 Check health

| URL | Expected |
|-----|----------|
| http://localhost:5001/health | `{"service": "appointment", "status": "UP"}` |
| http://localhost:5002/health | `{"service": "doctor", "status": "UP"}` |
| http://localhost:5003/health | `{"service": "billing", "status": "UP"}` |
| http://localhost:5004/health | `{"service": "patient", "status": "UP"}` |
| http://localhost:5005/health | `{"service": "notification", "status": "UP"}` |

### 6.8 Run the web app

1. Open the `webapp/` project in your IDE (IntelliJ, NetBeans or Eclipse).
2. Check the service URLs in `config.properties`.
3. Build the project and deploy it to Tomcat 10.x on port 8080.
4. Open `http://localhost:8080/<context-path>/login.jsp`.

### 6.9 Create test patients

Patients are created through the API (not with SQL) so that passwords are hashed.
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
| PUT | `/api/slots/{slot_id}/reserve` | Mark slot BOOKED | 404, 409 |
| PUT | `/api/slots/{slot_id}/release` | Mark slot AVAILABLE | 404, 409 |

### 7.2 Patient (5004)

| Method | Path | Description | Errors |
|--------|------|-------------|--------|
| POST | `/api/patients/register` | Create account | 400, 409, 503 |
| POST | `/api/patients/login` | Log in | 400, 401 |
| GET | `/api/patients/{patient_id}` | Profile | 404 |
| GET | `/api/patients/{patient_id}/appointments` | Profile and appointments | 404, 503 |
| PUT | `/api/patients/{patient_id}/visits` | Add one completed visit | 404 |

Register validation: name not empty, email contains `@`, phone is 11 digits starting with `01`,
password at least 6 characters, insurance plan must exist.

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
| PUT | `/api/appointments/{appointment_id}/cancel` | Cancel | 404, 409 |
| PUT | `/api/appointments/{appointment_id}/complete` | Mark completed | 404, 409 |
| PUT | `/api/appointments/{appointment_id}/reschedule` | Move to `new_slot_id` (F2) | 404, 409 |

Book body:

```json
{"patient_id": 3, "doctor_id": 1, "slot_id": 2, "reason": "Checkup"}
```

### 7.5 Notification (5005)

| Method | Path | Description | Errors |
|--------|------|-------------|--------|
| POST | `/api/notifications/send` | Send email and SMS, returns `{"logged": 2}` | 400, 404, 503 |
| GET | `/api/notifications?patient_id=3` | Patient's messages, newest first | 400 |

Send body (`type`: `CONFIRMED`, `CANCELLED`, `COMPLETED` or `RESCHEDULED`):

```json
{"appointment_id": 15, "type": "CONFIRMED"}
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
Same doctor only. The invoice does not change.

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

## 11. Web pages

| Page | Purpose |
|------|---------|
| `register.jsp` | Create an account and choose an insurance plan |
| `login.jsp` | Log in |
| `index.jsp` | Doctors list with specialty filter |
| `slots.jsp` | Available slots for a doctor |
| `book.jsp` | Booking summary and price breakdown |
| `confirmation.jsp` | Booking result |
| `my-appointments.jsp` | Appointments list with cancel (and reschedule) |
| `doctor.jsp` | Doctor dashboard (F1) |
| `error.jsp` | Friendly error messages |

JSP pages never call Flask directly: every call goes through a Servlet. Pages other than
login and register require a session.

## 12. Testing

1. Import `postman/medibook-22.postman_collection.json` into Postman.
2. Start MySQL and all five services.
3. Run the requests, including the error cases.

| Scenario | Expected |
|----------|----------|
| Book an available slot | 201, invoice saved, 2 rows in `notification_log` |
| Book the same slot again | 409 `SLOT_NOT_AVAILABLE` |
| Stop Billing, then book | 503, slot stays available |
| Stop Notification, then book | 201 with `"notification": "FAILED"` |
| Cancel, then book the same slot | Succeeds |

## 13. Troubleshooting

| Problem | Solution |
|---------|----------|
| `ModuleNotFoundError` | Activate the virtual environment and install the requirements |
| `Access denied for user 'clinic_user'` | Check the password in `config.py` or `DB_PASSWORD` |
| `Unknown database 'clinic_system'` | Run `schema.sql` |
| Port already in use | Stop the old process using that port |
| 503 `SERVICE_UNAVAILABLE` | Check `/health` on the services being called, and MySQL |