"""Appointment Service (port 5001): the orchestrator.

Owns the `appointments` table. It never reads another service's table:
patient, doctor/slot, invoice and notification data all come through REST.

Endpoints in this file
    GET  /health
    POST /api/appointments/book                    (section 6.1, 8 steps + compensation)
    GET  /api/appointments/{id}
    GET  /api/appointments?patient_id=3            (patient's list, newest first)
    GET  /api/appointments?doctor_id=1&date=...    (F1 doctor dashboard)
    PUT  /api/appointments/{id}/reschedule         (F2)
    PUT  /api/appointments/{id}/cancel             (section 6.2)
    PUT  /api/appointments/{id}/complete           (section 6.3)
"""

from datetime import datetime

import mysql.connector
from flask import Flask, jsonify, request
from werkzeug.exceptions import HTTPException

import config
from helpers import (
    ApiError, error_response, is_positive_int,
    query_all, execute, find_appointment, appointment_json,
    call_service, get_doctor, get_slot, get_patient,
    reserve_slot, release_slot, try_release_slot, send_notification,
)

app = Flask(__name__)
app.json.sort_keys = False   # keep keys in the order we write them
app.json.ensure_ascii = False


# ---------- Error handlers: every error uses the one JSON format ----------

@app.errorhandler(ApiError)
def handle_api_error(exc):
    return error_response(exc.status, exc.code, exc.message)


@app.errorhandler(mysql.connector.Error)
def handle_db_error(exc):
    app.logger.error("Database error: %s", exc)
    return error_response(503, "SERVICE_UNAVAILABLE", "Database is unavailable")


@app.errorhandler(HTTPException)
def handle_http_error(exc):
    codes = {400: "VALIDATION_ERROR", 404: "NOT_FOUND", 405: "METHOD_NOT_ALLOWED"}
    message = "Resource not found" if exc.code == 404 else exc.description
    return error_response(exc.code, codes.get(exc.code, "HTTP_ERROR"), message)


@app.errorhandler(Exception)
def handle_unexpected_error(exc):
    app.logger.exception("Unexpected error")
    return error_response(500, "INTERNAL_ERROR", "Unexpected server error")


# ---------- Small helpers ----------

def read_json_object():
    body = request.get_json(silent=True)
    if not isinstance(body, dict):
        raise ApiError(400, "VALIDATION_ERROR", "Body must be a JSON object")
    return body


def parse_positive_int(text, name):
    """Query-string numbers arrive as text: '3' -> 3, anything else -> 400."""
    if text is not None and text.isdigit() and int(text) > 0:
        return int(text)
    raise ApiError(400, "VALIDATION_ERROR", f"{name} must be a positive integer")


def is_valid_date(text):
    try:
        return datetime.strptime(text, "%Y-%m-%d").strftime("%Y-%m-%d") == text
    except (TypeError, ValueError):
        return False


class Lookup:
    """Fetches doctor / slot / patient data from the other services and
    remembers it, so a list of 20 appointments with the same doctor makes
    ONE doctor call instead of 20. A 404 gives None (the list still works);
    a 503 is not caught: if a service is down the whole request is 503."""

    def __init__(self):
        self._cache = {}

    def _get(self, kind, fetch, key):
        if (kind, key) not in self._cache:
            try:
                self._cache[(kind, key)] = fetch(key)
            except ApiError as exc:
                if exc.status != 404:
                    raise
                self._cache[(kind, key)] = None
        return self._cache[(kind, key)]

    def doctor(self, doctor_id):
        return self._get("doctor", get_doctor, doctor_id)

    def slot(self, slot_id):
        return self._get("slot", get_slot, slot_id)

    def patient(self, patient_id):
        return self._get("patient", get_patient, patient_id)


# ---------- Health ----------

@app.get("/health")
def health():
    return jsonify({"service": config.SERVICE_NAME, "status": "UP"}), 200


# ---------- Book (section 6.1) ----------

@app.post("/api/appointments/book")
def book():
    # Step 1: validate the body
    body = read_json_object()
    for field in ("patient_id", "doctor_id", "slot_id"):
        if not is_positive_int(body.get(field)):
            raise ApiError(400, "VALIDATION_ERROR", f"{field} must be a positive integer")
    reason = body.get("reason")
    if not isinstance(reason, str):
        raise ApiError(400, "VALIDATION_ERROR", "reason is required and must be text")
    reason = reason.strip()
    if len(reason) > 255:
        raise ApiError(400, "VALIDATION_ERROR", "reason must be at most 255 characters")
    patient_id, doctor_id, slot_id = body["patient_id"], body["doctor_id"], body["slot_id"]

    # Step 2: the patient must exist (404 / 503 come from get_patient)
    get_patient(patient_id)

    # Step 3: the slot must exist and belong to the requested doctor.
    # We also read the doctor now (name and room are needed in the answer),
    # so a Doctor-service problem is found BEFORE we change anything.
    slot = get_slot(slot_id)
    if slot["doctor_id"] != doctor_id:
        raise ApiError(400, "VALIDATION_ERROR",
                       f"Slot {slot_id} does not belong to doctor {doctor_id}")
    doctor = get_doctor(doctor_id)

    # Step 4: reserve the slot (one atomic UPDATE inside the Doctor service).
    # 409 SLOT_NOT_AVAILABLE if somebody else took it first.
    reserve_slot(slot_id)

    # From here the slot is BOOKED. If anything below fails we must undo it,
    # otherwise the slot would stay BOOKED with no appointment.

    # Step 5: save the appointment as CONFIRMED in our own table
    try:
        _, appointment_id = execute(
            "INSERT INTO appointments (patient_id, doctor_id, slot_id, reason, status)"
            " VALUES (%s, %s, %s, %s, 'CONFIRMED')",
            (patient_id, doctor_id, slot_id, reason),
        )
    except mysql.connector.Error as exc:
        app.logger.error("Could not save appointment: %s", exc)
        try_release_slot(slot_id, app.logger)
        raise ApiError(503, "SERVICE_UNAVAILABLE", "Database is unavailable")

    # Step 6: create the invoice in Billing
    try:
        response = call_service(
            "POST", f"{config.BILLING_URL}/api/billing/invoices", "Billing",
            json={"appointment_id": appointment_id,
                  "patient_id": patient_id, "doctor_id": doctor_id},
        )
        if response.status_code != 201:
            raise ApiError(503, "SERVICE_UNAVAILABLE",
                           f"Billing answered {response.status_code}")
        invoice = response.json()
        invoice_summary = {
            "total": invoice["total"],
            "insurance_covered": invoice["insurance_covered"],
            "booking_fee": invoice["booking_fee"],
        }
    except (ApiError, KeyError, TypeError) as exc:
        # Compensation: undo steps 4 and 5, then answer 503
        app.logger.error("Billing failed for appointment %s, undoing the booking (%s)",
                         appointment_id, exc)
        compensate_failed_booking(appointment_id, slot_id)
        raise ApiError(503, "SERVICE_UNAVAILABLE", "Billing service is unavailable")

    # Step 7: notify. A failure here does NOT fail the booking.
    notification = send_notification(appointment_id, "CONFIRMED", app.logger)

    # Step 8: 201 with the booking response (section 5.4)
    return jsonify({
        "appointment_id": appointment_id,
        "status": "CONFIRMED",
        "doctor": {"doctor_id": doctor["doctor_id"], "name": doctor["name"],
                   "room": doctor["room"]},
        "slot": {"slot_id": slot["slot_id"], "slot_date": slot["slot_date"],
                 "start_time": slot["start_time"]},
        "invoice": invoice_summary,
        "notification": notification,
    }), 201


def compensate_failed_booking(appointment_id, slot_id):
    """Undo a booking whose invoice could not be created:
    release the slot and mark the appointment CANCELLED.
    Each undo step is tried even if the other fails (the error is logged)."""
    try_release_slot(slot_id, app.logger)
    try:
        execute("UPDATE appointments SET status = 'CANCELLED' WHERE appointment_id = %s",
                (appointment_id,))
    except mysql.connector.Error as exc:
        app.logger.error("Compensation: could not cancel appointment %s (%s)",
                         appointment_id, exc)


# ---------- Read one / list ----------

@app.get("/api/appointments/<int:appointment_id>")
def get_appointment(appointment_id):
    row = find_appointment(appointment_id)
    if row is None:
        raise ApiError(404, "NOT_FOUND", f"Appointment {appointment_id} not found")
    return jsonify(appointment_json(row)), 200


@app.get("/api/appointments")
def list_appointments():
    # ?doctor_id=..&date=..  -> doctor dashboard (F1)
    # ?patient_id=..         -> that patient's appointments
    if request.args.get("doctor_id") is not None:
        return list_for_doctor_day()
    return list_for_patient()


def list_for_doctor_day():
    """F1. The appointments table has no date column, so we ask the Doctor
    service for each appointment's slot and keep the ones on the chosen date."""
    doctor_id = parse_positive_int(request.args.get("doctor_id"), "doctor_id")
    date = request.args.get("date", "")
    if not is_valid_date(date):
        raise ApiError(400, "VALIDATION_ERROR", "date is required in YYYY-MM-DD format")

    lookup = Lookup()
    get_doctor(doctor_id)   # 404 for an unknown doctor, 503 if Doctor is down

    rows = query_all(
        "SELECT appointment_id, patient_id, doctor_id, slot_id, reason, status"
        " FROM appointments WHERE doctor_id = %s ORDER BY appointment_id",
        (doctor_id,),
    )

    result = []
    for row in rows:
        slot = lookup.slot(row["slot_id"])
        if slot is None or slot["slot_date"] != date:
            continue
        patient = lookup.patient(row["patient_id"])
        item = appointment_json(row)
        item["patient_name"] = patient["name"] if patient else None
        item["slot_date"] = slot["slot_date"]
        item["start_time"] = slot["start_time"]
        result.append(item)

    result.sort(key=lambda item: (item["start_time"], item["appointment_id"]))
    return jsonify(result), 200


# ---------- Patient's list (newest first) ----------
def list_for_patient():
    """GET /api/appointments?patient_id=3 : newest first.
    Adds doctor_name, slot_date and start_time."""

    # 1. Validate patient_id
    patient_id = parse_positive_int(
        request.args.get("patient_id"), "patient_id"
    )
    

    try:
        # 2. Get patient's appointments from our database
        rows = query_all(
            "SELECT appointment_id, patient_id, doctor_id, slot_id, reason, status"
            " FROM appointments WHERE patient_id = %s ORDER BY appointment_id DESC",
            (patient_id,),
        )

        # 3. Get doctor and slot details from their services
        lookup = Lookup()
        result = []

        for row in rows:
            doctor = lookup.doctor(row["doctor_id"])
            slot = lookup.slot(row["slot_id"])

            item = appointment_json(row)
            item["doctor_name"] = doctor["name"] if doctor else None
            item["slot_date"] = slot["slot_date"] if slot else None
            item["start_time"] = slot["start_time"] if slot else None

            result.append(item)

        return jsonify(result), 200

    except ApiError:
        # Keep the original error status and message
        raise

    except mysql.connector.Error:
        raise ApiError(
            503, "SERVICE_UNAVAILABLE",
            "Could not retrieve patient appointments because the database is unavailable"
        )

    except (KeyError, TypeError, ValueError):
        raise ApiError(
            503, "SERVICE_UNAVAILABLE",
            "Could not retrieve patient appointments because the returned data is invalid"
        )

    lookup = Lookup()
    result = []
    for row in rows:
        doctor = lookup.doctor(row["doctor_id"])
        slot = lookup.slot(row["slot_id"])
        item = appointment_json(row)
        item["doctor_name"] = doctor["name"] if doctor else None
        item["slot_date"] = slot["slot_date"] if slot else None
        item["start_time"] = slot["start_time"] if slot else None
        result.append(item)
    return jsonify(result), 200


# ---------- Reschedule (F2, optional bonus) ----------

@app.put("/api/appointments/<int:appointment_id>/reschedule")
def reschedule(appointment_id):
    """Move a CONFIRMED appointment to another slot of the SAME doctor.
    Order from the brief: reserve the new slot FIRST, then release the old
    one, then update our row, then notify. The invoice does not change."""
    body = read_json_object()
    new_slot_id = body.get("new_slot_id")
    if not is_positive_int(new_slot_id):
        raise ApiError(400, "VALIDATION_ERROR", "new_slot_id must be a positive integer")

    appointment = find_appointment(appointment_id)
    if appointment is None:
        raise ApiError(404, "NOT_FOUND", f"Appointment {appointment_id} not found")
    if appointment["status"] != "CONFIRMED":
        raise ApiError(409, "INVALID_STATUS",
                       f"Appointment {appointment_id} is {appointment['status']}, not CONFIRMED")

    old_slot_id = appointment["slot_id"]
    if new_slot_id == old_slot_id:
        raise ApiError(400, "VALIDATION_ERROR", "The appointment is already on this slot")

    new_slot = get_slot(new_slot_id)
    if new_slot["doctor_id"] != appointment["doctor_id"]:
        raise ApiError(400, "VALIDATION_ERROR",
                       "Reschedule is only possible with the same doctor")

    # 1. reserve the new slot (409 SLOT_NOT_AVAILABLE if taken). Nothing changed yet.
    reserve_slot(new_slot_id)

    # 2. release the old slot. If this fails, give the new slot back.
    try:
        release_slot(old_slot_id)
    except ApiError:
        try_release_slot(new_slot_id, app.logger)
        raise

    # 3. point our appointment at the new slot
    try:
        changed, _ = execute(
            "UPDATE appointments SET slot_id = %s"
            " WHERE appointment_id = %s AND status = 'CONFIRMED'",
            (new_slot_id, appointment_id),
        )
    except mysql.connector.Error as exc:
        app.logger.error("Reschedule: could not update appointment %s (%s)",
                         appointment_id, exc)
        # undo: take the old slot back, give the new one back
        try:
            reserve_slot(old_slot_id)
        except ApiError as undo_exc:
            app.logger.error("Reschedule undo: could not re-reserve slot %s (%s)",
                             old_slot_id, undo_exc.message)
        try_release_slot(new_slot_id, app.logger)
        raise ApiError(503, "SERVICE_UNAVAILABLE", "Database is unavailable")

    if changed == 0:
        # Someone cancelled/completed it while we were working
        try_release_slot(new_slot_id, app.logger)
        raise ApiError(409, "INVALID_STATUS",
                       f"Appointment {appointment_id} is no longer CONFIRMED")

    # 4. notify (a failure does not undo the reschedule)
    notification = send_notification(appointment_id, "RESCHEDULED", app.logger)

    result = appointment_json(find_appointment(appointment_id))
    result["slot"] = {"slot_id": new_slot["slot_id"], "slot_date": new_slot["slot_date"],
                      "start_time": new_slot["start_time"]}
    result["notification"] = notification
    return jsonify(result), 200


# ---------- Cancel and Complete (sections 6.2 and 6.3) ----------

#- warning: مشكلة حصلت، لكن ممكن العملية تكمل.
#- error: مشكلة مهمة محتاجة متابعة.

# cancel app >> release slot (if not then restore app status if fail then function fail)
#>>release slot fail stop the function
#>> billing fail dont stop the function
@app.put("/api/appointments/<int:appointment_id>/cancel")
def cancel_appointment(appointment_id):

    appointment = find_appointment(appointment_id)

    # 1. Check appointment
    if not appointment:
        raise ApiError(404, "NOT_FOUND",
                       "There is no appointment with this ID")

    if appointment.get("status") != "CONFIRMED":
        raise ApiError(409, "INVALID_STATUS",
                       "Only confirmed appointments can be cancelled")

    slot_id = appointment.get("slot_id")

    # 2. Update appointment status
    try:
        changed_count, _ = execute(
            "UPDATE appointments SET status = %s "
            "WHERE appointment_id = %s AND status = %s",
            ("CANCELLED", appointment_id, "CONFIRMED")
        )
    except mysql.connector.Error:
        raise ApiError(503, "SERVICE_UNAVAILABLE",
                       "Database is unavailable")

    if changed_count == 0:
        raise ApiError(409, "INVALID_STATUS",
                       "Appointment status could not be updated")

    # 3. Release the slot
    try:
        release_slot(slot_id)

    except ApiError as exc:
        # Restore appointment status because slot release failed
        try:
            execute(
                "UPDATE appointments SET status = %s "
                "WHERE appointment_id = %s AND status = %s",
                ("CONFIRMED", appointment_id, "CANCELLED")
            )
            # if an error in restore app status (then) raise the release error and stop
        except mysql.connector.Error:
            raise ApiError(
                503, "SERVICE_UNAVAILABLE",
                "Slot release failed, and appointment status "
                "could not be restored"
            )

        raise exc

    # 4. Cancel Billing invoice
    billing_error = None

    try:
        response = call_service(
            "PUT",
            f"{config.BILLING_URL}/api/billing/invoices/{appointment_id}/cancel",
            "Billing"
        )

        if response.status_code != 200:
            raise ApiError(
                503, "SERVICE_UNAVAILABLE",
                "Billing Service could not cancel the invoice"
            )
    # take the error to be raised after notification 
    except ApiError as exc:
        billing_error = exc.message

    # 5. Send notification
    notification = send_notification(
        appointment_id, "CANCELLED", app.logger
    )

    # 6. Raise error if Billing failed
    if billing_error:
        raise ApiError(
            503, "SERVICE_UNAVAILABLE",
            "Appointment was cancelled successfully and slot was released, "
            "but invoice cancellation failed: " + billing_error
        )

    # 7. Return updated appointment
    updated_appointment = find_appointment(appointment_id)
    result = appointment_json(updated_appointment)

    return jsonify(result), 200

# complete: status -> COMPLETED, then +1 visit in Patient (undo if that fails)
@app.put("/api/appointments/<int:appointment_id>/complete")
def complete_appointment(appointment_id):

    appointment = find_appointment(appointment_id)

    # 1. Check appointment
    if not appointment:
        raise ApiError(404, "NOT_FOUND",
                       "There is no appointment with this ID")

    if appointment.get("status") != "CONFIRMED":
        raise ApiError(409, "INVALID_STATUS",
                       "Only confirmed appointments can be completed")

    patient_id = appointment.get("patient_id")

    # 2. Update appointment status
    try:
        changed_count, _ = execute(
            "UPDATE appointments SET status = %s "
            "WHERE appointment_id = %s AND status = %s",
            ("COMPLETED", appointment_id, "CONFIRMED")
        )

    except mysql.connector.Error:
        raise ApiError(503, "SERVICE_UNAVAILABLE",
                       "Database is unavailable")

    if changed_count == 0:
        raise ApiError(409, "INVALID_STATUS",
                       "Appointment status could not be updated to completed")

    # 3. Update patient's completed visits (this is what earns the loyalty discount).
    # If the Patient service cannot do it, undo step 2: otherwise the visit would be
    # lost forever (a COMPLETED appointment cannot be completed again).
    try:
        response = call_service(
            "PUT",
            f"{config.PATIENT_URL}/api/patients/{patient_id}/visits",
            "Patient"
        )

        if response.status_code != 200:
            raise ApiError(
                503, "SERVICE_UNAVAILABLE",
                "Patient service could not update completed visits"
            )

    except ApiError as exc:
        try:
            execute(
                "UPDATE appointments SET status = %s "
                "WHERE appointment_id = %s AND status = %s",
                ("CONFIRMED", appointment_id, "COMPLETED")
            )
        except mysql.connector.Error as db_exc:
            app.logger.error("Complete: could not restore appointment %s (%s)",
                             appointment_id, db_exc)
        raise ApiError(
            503, "SERVICE_UNAVAILABLE",
            "Appointment was not completed: " + exc.message
        )

    # 4. Send notification (a failure here never fails the operation)
    send_notification(appointment_id, "COMPLETED", app.logger)

    # 5. Return updated appointment
    result = appointment_json(find_appointment(appointment_id))
    return jsonify(result), 200


if __name__ == "__main__":
    # threaded=True matters: during book, Notification calls THIS service back
    # (GET /api/appointments/{id}) while we are still waiting for its answer.
    app.run(host=config.HOST, port=config.PORT, debug=False, threaded=True)
