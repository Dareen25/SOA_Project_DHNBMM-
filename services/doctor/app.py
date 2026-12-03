
import re
from datetime import datetime
from decimal import Decimal, ROUND_HALF_UP

import mysql.connector
from flask import Flask, jsonify, request
from werkzeug.exceptions import HTTPException

import config

app = Flask(__name__)
app.json.sort_keys = False      
app.json.ensure_ascii = False


def error_response(code, message, status):
    """The one error format used by every service."""
    return jsonify({"error": {"code": code, "message": message}}), status


def get_db_connection():
    return mysql.connector.connect(**config.DB_CONFIG)


def format_doctor(doctor_row):
    fee = Decimal(doctor_row["consultation_fee"]).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)
    return {
        "doctor_id": doctor_row["doctor_id"],
        "name": doctor_row["name"],
        "specialty": doctor_row["specialty"],
        "consultation_fee": float(fee),
        "room": doctor_row["room"],
    }


def format_slot(slot_row):
    start_time = (datetime.min + slot_row["start_time"]).strftime("%H:%M")
    return {
        "slot_id": slot_row["slot_id"],
        "doctor_id": slot_row["doctor_id"],
        "slot_date": slot_row["slot_date"].isoformat(),
        "start_time": start_time,
        "status": slot_row["status"],
    }


def find_doctor(cursor, doctor_id):
    cursor.execute("SELECT * FROM doctors WHERE doctor_id = %s", (doctor_id,))
    return cursor.fetchone()


def find_slot(cursor, slot_id):
    cursor.execute("SELECT * FROM slots WHERE slot_id = %s", (slot_id,))
    return cursor.fetchone()


def is_valid_date(text):
    """True only for a real date written as YYYY-MM-DD."""
    if not re.match(r"^\d{4}-\d{2}-\d{2}$", text):
        return False
    try:
        datetime.strptime(text, "%Y-%m-%d")
        return True
    except ValueError:
        return False


@app.route("/health", methods=["GET"])
def health():
    return jsonify({"service": config.SERVICE_NAME, "status": "UP"}), 200


@app.route("/api/doctors", methods=["GET"])
def list_doctors():
    specialty = request.args.get("specialty", "").strip()

    connection = get_db_connection()
    try:
        cursor = connection.cursor(dictionary=True)
        if specialty:
            cursor.execute("SELECT * FROM doctors WHERE specialty = %s ORDER BY doctor_id", (specialty,))
        else:
            cursor.execute("SELECT * FROM doctors ORDER BY doctor_id")
        doctor_rows = cursor.fetchall()

        doctors_list = [format_doctor(doctor_row) for doctor_row in doctor_rows]
        return jsonify(doctors_list), 200
    finally:
        connection.close()


@app.route("/api/doctors/<int:doctor_id>", methods=["GET"])
def get_doctor(doctor_id):
    connection = get_db_connection()
    try:
        cursor = connection.cursor(dictionary=True)
        doctor_row = find_doctor(cursor, doctor_id)
        if doctor_row is None:
            return error_response("NOT_FOUND", f"Doctor {doctor_id} not found", 404)
        return jsonify(format_doctor(doctor_row)), 200
    finally:
        connection.close()


@app.route("/api/doctors/<int:doctor_id>/slots", methods=["GET"])
def list_doctor_slots(doctor_id):
    date = request.args.get("date", "").strip()
    if date and not is_valid_date(date):
        return error_response("VALIDATION_ERROR", "date must be in YYYY-MM-DD format", 400)

    connection = get_db_connection()
    try:
        cursor = connection.cursor(dictionary=True)
        if find_doctor(cursor, doctor_id) is None:
            return error_response("NOT_FOUND", f"Doctor {doctor_id} not found", 404)

        if date:
            cursor.execute(
                "SELECT * FROM slots WHERE doctor_id = %s AND status = 'AVAILABLE' AND slot_date = %s "
                "ORDER BY slot_date, start_time",
                (doctor_id, date),
            )
        else:
            cursor.execute(
                "SELECT * FROM slots WHERE doctor_id = %s AND status = 'AVAILABLE' "
                "ORDER BY slot_date, start_time",
                (doctor_id,),
            )
        slot_rows = cursor.fetchall()

        slots_list = [format_slot(slot_row) for slot_row in slot_rows]
        return jsonify(slots_list), 200
    finally:
        connection.close()


@app.route("/api/slots/<int:slot_id>", methods=["GET"])
def get_slot(slot_id):
    connection = get_db_connection()
    try:
        cursor = connection.cursor(dictionary=True)
        slot_row = find_slot(cursor, slot_id)
        if slot_row is None:
            return error_response("NOT_FOUND", f"Slot {slot_id} not found", 404)
        return jsonify(format_slot(slot_row)), 200
    finally:
        connection.close()


@app.route("/api/slots/<int:slot_id>/reserve", methods=["PUT"])
def reserve_slot(slot_id):
    connection = get_db_connection()
    try:
        cursor = connection.cursor(dictionary=True)
        cursor.execute(
            "UPDATE slots SET status = 'BOOKED' WHERE slot_id = %s AND status = 'AVAILABLE'",
            (slot_id,),
        )
        connection.commit()

        if cursor.rowcount == 0:
            if find_slot(cursor, slot_id) is None:
                return error_response("NOT_FOUND", f"Slot {slot_id} not found", 404)
            return error_response("SLOT_NOT_AVAILABLE", f"Slot {slot_id} is already booked", 409)

        return jsonify(format_slot(find_slot(cursor, slot_id))), 200
    finally:
        connection.close()


@app.route("/api/slots/<int:slot_id>/release", methods=["PUT"])
def release_slot(slot_id):
    connection = get_db_connection()
    try:
        cursor = connection.cursor(dictionary=True)
        cursor.execute(
            "UPDATE slots SET status = 'AVAILABLE' WHERE slot_id = %s AND status = 'BOOKED'",
            (slot_id,),
        )
        connection.commit()

        if cursor.rowcount == 0:
            if find_slot(cursor, slot_id) is None:
                return error_response("NOT_FOUND", f"Slot {slot_id} not found", 404)
            return error_response("INVALID_STATUS", f"Slot {slot_id} is not booked", 409)

        return jsonify(format_slot(find_slot(cursor, slot_id))), 200
    finally:
        connection.close()


@app.errorhandler(mysql.connector.Error)
def handle_database_error(exc):
    app.logger.error("Database error: %s", exc)
    return error_response("SERVICE_UNAVAILABLE", "Database is unavailable", 503)


@app.errorhandler(HTTPException)
def handle_http_error(exc):
    codes = {400: "VALIDATION_ERROR", 404: "NOT_FOUND", 405: "METHOD_NOT_ALLOWED"}
    code = codes.get(exc.code, "HTTP_ERROR")
    message = "Resource not found" if exc.code == 404 else exc.description
    return error_response(code, message, exc.code)


@app.errorhandler(Exception)
def handle_unexpected_error(exc):
    app.logger.exception("Unexpected error")
    return error_response("INTERNAL_ERROR", "Unexpected server error", 500)


if __name__ == "__main__":
    app.run(host=config.HOST, port=config.PORT, debug=False)
