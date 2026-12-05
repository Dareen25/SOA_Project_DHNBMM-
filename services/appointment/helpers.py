"""Shared helpers for the Appointment Service: errors, database access,
and calls to the other services."""

import mysql.connector
import requests
from flask import jsonify

import config


# ---------- One error format (ground rule 3) ----------

class ApiError(Exception):
    """Raise this anywhere; app.py turns it into
    {"error": {"code": ..., "message": ...}} with the right HTTP status."""

    def __init__(self, status, code, message):
        super().__init__(message)
        self.status = status
        self.code = code
        self.message = message


def error_response(status, code, message):
    return jsonify({"error": {"code": code, "message": message}}), status


# ---------- Validation ----------

def is_positive_int(value):
    # bool is a subclass of int in Python, so True must be rejected explicitly
    return isinstance(value, int) and not isinstance(value, bool) and value > 0


# ---------- Database (only the `appointments` table is used here) ----------

def get_connection():
    return mysql.connector.connect(**config.DB_CONFIG)


def query_one(sql, params=()):
    conn = get_connection()
    try:
        cursor = conn.cursor(dictionary=True)
        cursor.execute(sql, params)
        return cursor.fetchone()
    finally:
        conn.close()


def query_all(sql, params=()):
    conn = get_connection()
    try:
        cursor = conn.cursor(dictionary=True)
        cursor.execute(sql, params)
        return cursor.fetchall()
    finally:
        conn.close()


def execute(sql, params=()):
    """Run an INSERT/UPDATE and commit. Returns (changed rows, new id)."""
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute(sql, params)
        conn.commit()          # without this the change is lost
        return cursor.rowcount, cursor.lastrowid
    finally:
        conn.close()


def find_appointment(appointment_id):
    return query_one(
        "SELECT appointment_id, patient_id, doctor_id, slot_id, reason, status"
        " FROM appointments WHERE appointment_id = %s",
        (appointment_id,),
    )


def appointment_json(row):
    return {
        "appointment_id": row["appointment_id"],
        "patient_id": row["patient_id"],
        "doctor_id": row["doctor_id"],
        "slot_id": row["slot_id"],
        "reason": row["reason"],
        "status": row["status"],
    }


# ---------- Calls to other services (ground rules 4 and 5) ----------

def call_service(method, url, service_name, json=None):
    """Call another service with timeout=3.

    Returns the `requests` response so the caller can look at the status
    code (each step of a flow reacts differently to 404 / 409).
    If the service is down, too slow, or answers with something that is
    not JSON, raise 503 SERVICE_UNAVAILABLE. Never crash.
    """
    try:
        response = requests.request(
            method, url, json=json, timeout=config.REQUEST_TIMEOUT
        )
        response.json()  # every service must answer JSON; HTML means trouble
        return response
    except (requests.RequestException, ValueError):
        raise ApiError(
            503, "SERVICE_UNAVAILABLE", f"{service_name} service is unavailable"
        )


def get_or_fail(url, service_name, not_found_message):
    """GET that must succeed: 404 stays 404, any other problem is 503.
    Returns the parsed JSON body."""
    response = call_service("GET", url, service_name)
    if response.status_code == 404:
        raise ApiError(404, "NOT_FOUND", not_found_message)
    if response.status_code != 200:
        raise ApiError(
            503, "SERVICE_UNAVAILABLE", f"{service_name} service is unavailable"
        )
    return response.json()


def get_doctor(doctor_id):
    return get_or_fail(
        f"{config.DOCTOR_URL}/api/doctors/{doctor_id}",
        "Doctor", f"Doctor {doctor_id} not found",
    )


def get_slot(slot_id):
    return get_or_fail(
        f"{config.DOCTOR_URL}/api/slots/{slot_id}",
        "Doctor", f"Slot {slot_id} not found",
    )


def get_patient(patient_id):
    return get_or_fail(
        f"{config.PATIENT_URL}/api/patients/{patient_id}",
        "Patient", f"Patient {patient_id} not found",
    )


def reserve_slot(slot_id):
    """PUT .../reserve. 409 -> SLOT_NOT_AVAILABLE, 404 -> NOT_FOUND."""
    response = call_service(
        "PUT", f"{config.DOCTOR_URL}/api/slots/{slot_id}/reserve", "Doctor"
    )
    if response.status_code == 200:
        return
    if response.status_code == 409:
        raise ApiError(409, "SLOT_NOT_AVAILABLE", f"Slot {slot_id} is already booked")
    if response.status_code == 404:
        raise ApiError(404, "NOT_FOUND", f"Slot {slot_id} not found")
    raise ApiError(503, "SERVICE_UNAVAILABLE", "Doctor service is unavailable")


def release_slot(slot_id):
    """PUT .../release. Raises ApiError if it fails."""
    response = call_service(
        "PUT", f"{config.DOCTOR_URL}/api/slots/{slot_id}/release", "Doctor"
    )
    if response.status_code != 200:
        raise ApiError(
            503, "SERVICE_UNAVAILABLE", f"Could not release slot {slot_id}"
        )


def try_release_slot(slot_id, log):
    """Best-effort release used inside compensation: a failure is logged,
    never raised, so the rest of the undo steps still run."""
    try:
        release_slot(slot_id)
    except ApiError as exc:
        log.error("Compensation: could not release slot %s (%s)", slot_id, exc.message)


def send_notification(appointment_id, notification_type, log):
    """POST /api/notifications/send. Returns "SENT" or "FAILED".
    A notification problem never breaks the main operation."""
    try:
        response = call_service(
            "POST",
            f"{config.NOTIFICATION_URL}/api/notifications/send",
            "Notification",
            json={"appointment_id": appointment_id, "type": notification_type},
        )
        if response.status_code == 201:
            return "SENT"
        log.warning("Notification returned %s for appointment %s",
                    response.status_code, appointment_id)
    except ApiError as exc:
        log.warning("Notification failed for appointment %s: %s",
                    appointment_id, exc.message)
    return "FAILED"
