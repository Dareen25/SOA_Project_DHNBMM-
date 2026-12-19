from decimal import Decimal, ROUND_HALF_UP

import mysql.connector
import requests
from flask import Flask, jsonify, request
from werkzeug.exceptions import HTTPException

import config

app = Flask(__name__)

MONEY_FIELDS = ("consultation_fee", "loyalty_discount", "insurance_covered", "booking_fee", "total")


# ---------- Errors ----------

class ApiError(Exception):
    def __init__(self, status, code, message):
        super().__init__(message)
        self.status = status
        self.code = code
        self.message = message


def error(status, code, message):
    return jsonify({"error": {"code": code, "message": message}}), status


@app.errorhandler(ApiError)
def handle_api_error(e):
    return error(e.status, e.code, e.message)


@app.errorhandler(mysql.connector.Error)
def handle_db_error(e):
    app.logger.exception(e)
    return error(503, "SERVICE_UNAVAILABLE", "Database is unavailable")


@app.errorhandler(Exception)
def handle_other_error(e):
    if isinstance(e, HTTPException):
        code = "NOT_FOUND" if e.code == 404 else "VALIDATION_ERROR"
        return error(e.code, code, e.description)
    app.logger.exception(e)
    return error(500, "INTERNAL_ERROR", "Unexpected error")


# ---------- Database ----------

def get_connection():
    return mysql.connector.connect(**config.DB_CONFIG)


def query_one(sql, params):
    conn = get_connection()
    try:
        cursor = conn.cursor(dictionary=True)
        cursor.execute(sql, params)
        return cursor.fetchone()
    finally:
        conn.close()


def execute(sql, params):
    # Run INSERT/UPDATE, commit, and return (changed rows, new id)
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute(sql, params)
        conn.commit()
        return cursor.rowcount, cursor.lastrowid
    finally:
        conn.close()


def find_plan(plan_code):
    return query_one("SELECT * FROM insurance_plans WHERE plan_code = %s", (plan_code,))

def find_invoice(appointment_id):
    # Keep cancelled invoices queryable so callers can inspect invoice history.
    return query_one(
        "SELECT * FROM invoices "
        "WHERE appointment_id = %s",
        (appointment_id,)
    )

def invoice_json(row):
    data = {
        "invoice_id": row["invoice_id"],
        "appointment_id": row["appointment_id"],
        "patient_id": row["patient_id"],
        "status": row["status"],
    }
    for field in MONEY_FIELDS:
        data[field] = float(row[field])
    return data


# ---------- Helpers ----------

def read_ids(*names):
    # Read the JSON body and check that every ID is a positive integer
    body = request.get_json(silent=True)
    if not isinstance(body, dict):
        raise ApiError(400, "VALIDATION_ERROR", "Body must be a JSON object")
    values = []
    for name in names:
        value = body.get(name)
        if type(value) is not int or value <= 0:
            raise ApiError(400, "VALIDATION_ERROR", f"{name} must be a positive integer")
        values.append(value)
    return values


def call_service(url, service_name, not_found_message):
    # GET another service. 404 stays 404, any other problem becomes 503.
    unavailable = ApiError(503, "SERVICE_UNAVAILABLE", f"{service_name} service is unavailable")
    try:
        response = requests.get(url, timeout=3)
        if response.status_code == 404:
            raise ApiError(404, "NOT_FOUND", not_found_message)
        if response.status_code != 200:
            raise unavailable
        return response.json()
    except (requests.RequestException, ValueError):
        raise unavailable


def money(value):
    return Decimal(value).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)


# ---------- Business logic ----------

def calculate(fee, completed_visits, plan):
    fee = money(fee)

    discount = money(0)
    if completed_visits >= config.LOYALTY_THRESHOLD:
        discount = money(fee * config.LOYALTY_RATE)

    after_discount = fee - discount

    covered = money(0)
    if plan:
        covered = money(after_discount * plan["coverage_percent"] / 100)
        covered = min(covered, money(plan["max_coverage"]))

    booking_fee = money(config.BOOKING_FEE)
    total = after_discount - covered + booking_fee

    return {
        "consultation_fee": fee,
        "loyalty_discount": discount,
        "insurance_covered": covered,
        "booking_fee": booking_fee,
        "total": money(total),
    }


def build_price(patient_id, doctor_id):
    # Collect data from Doctor and Patient services, then calculate.
    doctor = call_service(f"{config.DOCTOR_URL}/api/doctors/{doctor_id}", "Doctor", f"Doctor {doctor_id} not found")
    patient = call_service(f"{config.PATIENT_URL}/api/patients/{patient_id}", "Patient", f"Patient {patient_id} not found")

    plan = None
    plan_code = patient.get("insurance_plan_code")
    if plan_code:
        plan = find_plan(plan_code)
        if plan is None:
            raise ApiError(404, "NOT_FOUND", f"Plan {plan_code} not found")

    price = calculate(Decimal(str(doctor["consultation_fee"])), patient.get("completed_visits", 0), plan)
    return price, plan_code


# ---------- Endpoints ----------

@app.get("/health")
def health():
    return jsonify({"service": config.SERVICE_NAME, "status": "UP"})


@app.get("/api/billing/plans/<plan_code>")
def get_plan(plan_code):
    plan = find_plan(plan_code)
    if plan is None:
        raise ApiError(404, "NOT_FOUND", f"Plan {plan_code} not found")
    plan["coverage_percent"] = float(plan["coverage_percent"])
    plan["max_coverage"] = float(plan["max_coverage"])
    return jsonify(plan)


@app.post("/api/billing/quote")
def quote():
    patient_id, doctor_id = read_ids("patient_id", "doctor_id")
    price, plan_code = build_price(patient_id, doctor_id)

    result = {field: float(price[field]) for field in MONEY_FIELDS}
    result.update(patient_id=patient_id, doctor_id=doctor_id, insurance_plan=plan_code)
    return jsonify(result)


@app.post("/api/billing/invoices")
def create_invoice():
    appointment_id, patient_id, doctor_id = read_ids(
        "appointment_id", "patient_id", "doctor_id")
    duplicate = ApiError(409, "INVALID_STATUS", f"Appointment {appointment_id} already has an invoice")
    if find_invoice(appointment_id):
        raise duplicate

    price, _ = build_price(patient_id, doctor_id)

    try:
        execute(
            "INSERT INTO invoices (appointment_id, patient_id, consultation_fee,"
            " loyalty_discount, insurance_covered, booking_fee, total)"
            " VALUES (%s, %s, %s, %s, %s, %s, %s)",
            (appointment_id, patient_id,
             *(price[field] for field in MONEY_FIELDS)),
        )
    except mysql.connector.IntegrityError:
        # Another request saved the same appointment first
        raise duplicate

    invoice = invoice_json(find_invoice(appointment_id))
    print(f"[{config.CLINIC_NAME}] Invoice for appointment #{appointment_id}:"f" {invoice['total']:.2f} EGP")
    return jsonify(invoice), 201


@app.get("/api/billing/invoices/<int:appointment_id>")
def get_invoice(appointment_id):
    invoice = find_invoice(appointment_id)
    if invoice is None:
        raise ApiError(404, "NOT_FOUND", f"No invoice for appointment {appointment_id}")
    return jsonify(invoice_json(invoice))


@app.put("/api/billing/invoices/<int:appointment_id>/cancel")
def cancel_invoice(appointment_id):
    changed, _ = execute(
        "UPDATE invoices SET status = 'CANCELLED'"
        " WHERE appointment_id = %s AND status = 'ISSUED'",
        (appointment_id,),
    )
    # The lookup includes CANCELLED rows; distinguish a missing invoice from a repeated cancel.
    invoice = find_invoice(appointment_id)
    if invoice is None:
        raise ApiError(404, "NOT_FOUND", f"No invoice for appointment {appointment_id}")
    if changed == 0:
        raise ApiError(409, "INVALID_STATUS", "Invoice is already cancelled")
    return jsonify(invoice_json(invoice))


if __name__ == "__main__":
    app.run(host=config.HOST, port=config.PORT, debug=False)