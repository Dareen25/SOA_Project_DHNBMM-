import mysql.connector
import requests
from flask import Flask, request, jsonify
from werkzeug.exceptions import HTTPException

import config

app = Flask(__name__)

VALID_TYPES = {"CONFIRMED", "CANCELLED", "COMPLETED", "RESCHEDULED"}
TYPE_WORD = {
    "CONFIRMED": "confirmed",
    "CANCELLED": "cancelled",
    "COMPLETED": "completed",
    "RESCHEDULED": "rescheduled",
}


# errors
class ApiError(Exception):
    def __init__(self, status, code, message):
        self.status, self.code, self.message = status, code, message


@app.errorhandler(ApiError)
def handle_api_error(e):
    return jsonify({"error": {"code": e.code, "message": e.message}}), e.status


@app.errorhandler(mysql.connector.Error)
def handle_db_error(e):
    app.logger.exception(e)
    return jsonify({"error": {"code": "SERVICE_UNAVAILABLE",
                              "message": "Database is unavailable"}}), 503


@app.errorhandler(Exception)
def handle_other_error(e):
    # never return an HTML error page
    if isinstance(e, HTTPException):
        code = "NOT_FOUND" if e.code == 404 else "VALIDATION_ERROR"
        return jsonify({"error": {"code": code, "message": e.description}}), e.code
    app.logger.exception(e)
    return jsonify({"error": {"code": "INTERNAL_ERROR",
                              "message": "Unexpected server error"}}), 500


# helpers
def get_db():
    return mysql.connector.connect(**config.DB_CONFIG)


def call_get(base_url, path, what):
    """GET another service. 404 -> NOT_FOUND, down/timeout/5xx -> 503."""
    try:
        r = requests.get(base_url + path, timeout=config.REQUEST_TIMEOUT)
    except requests.exceptions.RequestException:
        raise ApiError(503, "SERVICE_UNAVAILABLE", f"{what} service is unavailable")
    if r.status_code == 404:
        raise ApiError(404, "NOT_FOUND", f"{what} not found")
    if r.status_code >= 500:
        raise ApiError(503, "SERVICE_UNAVAILABLE", f"{what} service is unavailable")
    if r.status_code != 200:
        raise ApiError(503, "SERVICE_UNAVAILABLE", f"{what} service returned {r.status_code}")
    try:
        return r.json()
    except ValueError:
        raise ApiError(503, "SERVICE_UNAVAILABLE", f"{what} service returned invalid JSON")


def is_positive_int(v):
    return isinstance(v, int) and not isinstance(v, bool) and v > 0


def build_messages(ntype, appt_id, patient, doctor, slot, total):
    word = TYPE_WORD[ntype]
    first_name = patient["name"].split()[0]
    when = f"{slot['slot_date']} at {slot['start_time']}"

    subject = f"[{config.CLINIC_NAME}] Appointment #{appt_id} {word}"
    body = (f"Dear {first_name}, your appointment with {doctor['name']} "
            f"is on {when}, room {doctor['room']}.")
    sms = f"{config.CLINIC_NAME}: Appt #{appt_id} {word} {slot['slot_date']} {slot['start_time']}."

    if ntype == "CONFIRMED":
        body += f" Amount due: {total:.2f} EGP."
        sms += f" Pay {total:.2f} EGP."
    elif ntype == "CANCELLED":
        body = (f"Dear {first_name}, your appointment #{appt_id} with {doctor['name']} "
                f"on {when} has been cancelled.")
    elif ntype == "COMPLETED":
        body = (f"Dear {first_name}, your visit with {doctor['name']} "
                f"on {slot['slot_date']} is completed. Thank you!")
    elif ntype == "RESCHEDULED":
        body = (f"Dear {first_name}, your appointment #{appt_id} with {doctor['name']} "
                f"has been moved to {when}, room {doctor['room']}.")

    email_text = f"EMAIL TO: {patient['email']}\nSubject: {subject}\nBody: {body}"
    sms_text = f"SMS TO: {patient['phone']} | {sms}"
    return email_text, body, sms_text, sms


# endpoints
@app.route("/health")
def health():
    return jsonify({"service": config.SERVICE_NAME, "status": "UP"})


@app.route("/api/notifications/send", methods=["POST"])
def send_notification():
    data = request.get_json(silent=True)
    if not isinstance(data, dict):
        raise ApiError(400, "VALIDATION_ERROR", "Body must be a JSON object")
    appt_id = data.get("appointment_id")
    ntype = data.get("type")

    if not is_positive_int(appt_id):
        raise ApiError(400, "VALIDATION_ERROR", "appointment_id must be a positive integer")
    if ntype not in VALID_TYPES:
        raise ApiError(400, "VALIDATION_ERROR", f"type must be one of {sorted(VALID_TYPES)}")

    # 1. Appointment
    appt = call_get(config.APPOINTMENT_URL, f"/api/appointments/{appt_id}", "Appointment")
    # 2. Patient
    patient = call_get(config.PATIENT_URL, f"/api/patients/{appt['patient_id']}", "Patient")
    # 3. Doctor + Slot (two calls)
    doctor = call_get(config.DOCTOR_URL, f"/api/doctors/{appt['doctor_id']}", "Doctor")
    slot = call_get(config.DOCTOR_URL, f"/api/slots/{appt['slot_id']}", "Slot")
    # 4. Billing (CONFIRMED only)
    total = None
    if ntype == "CONFIRMED":
        invoice = call_get(config.BILLING_URL, f"/api/billing/invoices/{appt_id}", "Invoice")
        total = float(invoice["total"])

    # 5. print + log
    email_text, email_body, sms_text, sms_body = build_messages(
        ntype, appt_id, patient, doctor, slot, total)
    print(email_text, flush=True)
    print(sms_text, flush=True)

    conn = get_db()
    try:
        cur = conn.cursor()
        sql = ("INSERT INTO notification_log (appointment_id, patient_id, channel, type, message) "
               "VALUES (%s, %s, %s, %s, %s)")
        cur.execute(sql, (appt_id, appt["patient_id"], "EMAIL", ntype, email_body))
        cur.execute(sql, (appt_id, appt["patient_id"], "SMS", ntype, sms_body))
        conn.commit()
    finally:
        conn.close()

    return jsonify({"logged": 2}), 201


@app.route("/api/notifications")
def list_notifications():
    raw = request.args.get("patient_id")
    if raw is None or not raw.isdigit() or int(raw) <= 0:
        raise ApiError(400, "VALIDATION_ERROR", "patient_id is required and must be a positive integer")

    conn = get_db()
    try:
        cur = conn.cursor(dictionary=True)
        cur.execute("SELECT notification_id, appointment_id, patient_id, channel, type, "
                    "message, sent_at FROM notification_log "
                    "WHERE patient_id = %s ORDER BY sent_at DESC, notification_id DESC",
                    (int(raw),))
        rows = cur.fetchall()
    finally:
        conn.close()

    for r in rows:
        r["sent_at"] = r["sent_at"].strftime("%Y-%m-%d %H:%M:%S")
    return jsonify(rows)


if __name__ == "__main__":
    app.run(host=config.HOST, port=config.PORT, debug=False, threaded=True)
