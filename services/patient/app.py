
from flask import Flask, request, jsonify
from werkzeug.security import generate_password_hash, check_password_hash
from mysql.connector import IntegrityError
import mysql.connector
import requests
import re # for match patern
from urllib.parse import quote
from werkzeug.exceptions import HTTPException

from config import (
    SERVICE_NAME, HOST, PORT,
    DB_CONFIG, BILLING_URL ,APPOINTMENT_URL
)

app = Flask(__name__)


# ==================================================
# DATABASE CONNECTION
# ==================================================

def get_db_connection():
    # Create a new connection to MySQL using the settings in config.py
    return mysql.connector.connect(**DB_CONFIG)


# ==================================================
# COMMON ERROR RESPONSE
# ==================================================

def error_response(code, message, status):
    # Return errors in one JSON format
    return jsonify({
        "error": {
            "code": code,
            "message": message
        }
    }), status

# ==================================================
# GLOBAL ERROR HANDLERS
# Ground rules 3 and 5: every error is JSON in the one format,
# never an HTML page (unknown route, wrong method, crash, DB down).
# ==================================================

@app.errorhandler(mysql.connector.Error)
def handle_database_error(exc):
    app.logger.error("Database error: %s", exc)
    return error_response("SERVICE_UNAVAILABLE", "Database is unavailable", 503)


@app.errorhandler(HTTPException)
def handle_http_error(exc):
    codes = {400: "VALIDATION_ERROR", 404: "NOT_FOUND", 405: "METHOD_NOT_ALLOWED"}
    message = "Resource not found" if exc.code == 404 else exc.description
    return error_response(codes.get(exc.code, "HTTP_ERROR"), message, exc.code)


@app.errorhandler(Exception)
def handle_unexpected_error(exc):
    app.logger.exception("Unexpected error")
    return error_response("INTERNAL_ERROR", "Unexpected server error", 500)


# Helper functions
def get_patient_profile_by_id(patient_id):

    conn = None
    cursor = None
    try:
        conn = get_db_connection()
        cursor = conn.cursor(dictionary=True)

        cursor.execute("""
            SELECT patient_id, name, email, phone,
                   insurance_plan_code, completed_visits
            FROM patients
            WHERE patient_id = %s
        """, (patient_id,))

        patient = cursor.fetchone()

        return patient

    finally:
        if cursor:
            cursor.close()

        if conn and conn.is_connected():
            conn.close()

def get_patient_by_email(email):
    conn = None
    cursor = None

    try:
        conn = get_db_connection()
        cursor = conn.cursor(dictionary=True)

        cursor.execute("""
            SELECT patient_id, name, email, password_hash
            FROM patients
            WHERE email = %s
        """, (email,))

        patient = cursor.fetchone()

        return patient

    finally:
        if cursor:
            cursor.close()

        if conn and conn.is_connected():
            conn.close()
# ==================================================
# REGISTER VALIDATION
# ==================================================

def validate_patient_data(data):  # take data as Dict

    # Java sends full_name, but we also accept name for compatibility
    name = data.get("full_name") or data.get("name")  # data.get() >> if it is empty get none , no errors
    email = data.get("email")
    phone = data.get("phone")
    password = data.get("password")

    # Check that all required fields are provided
    if not all([name, email, phone, password]):
        return "All required fields must be provided"

    # Check name is a non-empty string
    if not isinstance(name, str) or not name.strip(): # remove spaces so if it is onlyt space so it empty
        return "Name cannot be empty"

    # Basic email validation
    if not isinstance(email, str) or "@" not in email:
        return "Invalid email"

    # Phone must contain exactly 11 digits and start with 01
    if not isinstance(phone, str) or not re.fullmatch(r"01[0-9]{9}", phone):
        return "Phone must be 11 digits and start with 01"

    # Password must contain at least 6 characters
    if not isinstance(password, str) or len(password) < 6:
        return "Password must be at least 6 characters"

    return None


# ==================================================
# REGISTER PATIENT
# POST /api/patients/register
# ==================================================

@app.route("/api/patients/register", methods=["POST"])
def register():

    # Read the incoming JSON request
    data = request.get_json(silent=True)

    # Make sure the request body is a valid JSON object
    if not isinstance(data, dict):
        return error_response("VALIDATION_ERROR", "Invalid JSON body", 400)

    # 1. Validate the received data
    validation_error = validate_patient_data(data)

    if validation_error:
        return error_response("VALIDATION_ERROR", validation_error, 400)

    # 2. Get patient information
    # Accept full_name from Java, with name as a fallback
    name = (data.get("full_name") or data.get("name")).strip()
    email = data["email"].strip()
    phone = data["phone"]
    password = data["password"]

    # 3. Handle insurance plan
    plan_code = data.get("insurance_plan_code")

    # Java sends "none" when no insurance plan is selected.
    # Convert it to None so MySQL stores NULL.
    if isinstance(plan_code, str) and plan_code.strip().lower() in ("", "none"):
        plan_code = None
    elif isinstance(plan_code, str):
        plan_code = plan_code.strip().upper()   # plan codes are stored in upper case

    # 4. If a plan was selected, verify it through Billing Service
    if plan_code is not None:

        if not isinstance(plan_code, str):
            return error_response(
                "VALIDATION_ERROR",
                "Invalid insurance plan code",
                400
            )

        try:
            response = requests.get(
                f"{BILLING_URL}/api/billing/plans/{quote(plan_code, safe='')}",
                timeout=3
            )

            # Plan does not exist
            if response.status_code == 404:
                return error_response(
                    "VALIDATION_ERROR",
                    "Insurance plan does not exist",
                    400
                )

            # Billing returned an unexpected response
            if response.status_code != 200:
                return error_response(
                    "SERVICE_UNAVAILABLE",
                    "Billing service is unavailable",
                    503
                )

        # Billing service is unreachable or request timed out
        except requests.RequestException:
            return error_response(
                "SERVICE_UNAVAILABLE",
                "Billing service is unavailable",
                503
            )

    # 5. Hash the password before storing it.
    # Never store the original password in the database.
    password_hash = generate_password_hash(password)

    conn = None
    cursor = None

    try:
        # 6. Connect to the database
        conn = get_db_connection()
        cursor = conn.cursor(dictionary=True)

        # 7. Insert the new patient
        # %s placeholders keep user input separate from the SQL statement.
        sql = """
            INSERT INTO patients
            (name, email, phone, password_hash, insurance_plan_code)
            VALUES (%s, %s, %s, %s, %s)
        """

        cursor.execute(sql, (
            name,
            email,
            phone,
            password_hash,
            plan_code
        ))

        # Save the INSERT operation
        conn.commit()

        # Get the ID generated automatically by MySQL
        patient_id = cursor.lastrowid

        # 8. Return patient information without password_hash
        return jsonify({
            "patient_id": patient_id,
            "name": name,
            "email": email,
            "phone": phone,
            "insurance_plan_code": plan_code,
            "completed_visits": 0
        }), 201

    # Handle database integrity errors, such as a duplicate email
    except IntegrityError:
        if conn:
            conn.rollback()

        return error_response(
            "EMAIL_EXISTS",
            "Email already exists",
            409
        )

    # Handle other MySQL errors
    except mysql.connector.Error:
        if conn:
            conn.rollback()

        return error_response(
            "SERVICE_UNAVAILABLE",
            "Database is unavailable",
            503
        )

    # Always close the cursor and connection, even if an error or return occurs
    finally:
        if cursor:
            cursor.close()

        if conn and conn.is_connected():
            conn.close()


# ==================================================
# PATIENT LOGIN
# POST /api/patients/login
# ==================================================

@app.route("/api/patients/login", methods=["POST"]) # Post so password is sent in body not url
def login() :
    
    data = request.get_json(silent=True)
    if not isinstance(data, dict):
        return error_response("VALIDATION_ERROR", "Invalid JSON body", 400)

    email = data.get("email")
    password = data.get("password")
    
    if not email or not password:
            return error_response(
                "VALIDATION_ERROR",
                "Email and password are required",
                400
            )

    # Basic validation :
    if not isinstance(email, str) or "@" not in email:
        return error_response("VALIDATION_ERROR", "Invalid email", 400)
    
    if not isinstance(password, str):
        return error_response("VALIDATION_ERROR", "Invalid password", 400)
    # NOTE: no length check here. A wrong password is always 401 INVALID_CREDENTIALS,
    # even a short one (the 6-character rule only applies when registering).

    
    # search/check in database
    try:
        
        patient = get_patient_by_email(email)

        if  not patient or not check_password_hash(patient["password_hash"] ,password) :
            return error_response("INVALID_CREDENTIALS", "Wrong email or password", 401)

        return jsonify ({ "patient_id": patient["patient_id"], "name":patient["name"] }) , 200
    
    except mysql.connector.Error:
        return error_response(
            "SERVICE_UNAVAILABLE",
            "Database is unavailable",
            503
        )
   




# ==================================================
# GET PATIENT PROFILE
# GET /api/patients/{patient_id}
# ==================================================

@app.route("/api/patients/<int:patient_id>", methods=["GET"])
def get_patient(patient_id):
    try:
        profile = get_patient_profile_by_id(patient_id)

        if not profile :
            return error_response("NOT_FOUND" , "PatientId Not found " , 404)
        return jsonify(profile) , 200

    except mysql.connector.Error:
            return error_response(
                "SERVICE_UNAVAILABLE",
                "Database is unavailable",
                503
            )
        


# ==================================================
# UPDATE COMPLETED VISITS
# PUT /api/patients/{patient_id}/visits
# Used when an appointment is completed
# ==================================================

@app.route("/api/patients/<int:patient_id>/visits", methods=["PUT"])
def update_visits(patient_id):
    conn = None
    cursor = None
    try:
        conn = get_db_connection()
        cursor = conn.cursor(dictionary=True)

        sql = """ Update patients
                  Set completed_visits =completed_visits + 1
                  WHERE patient_id = %s"""

        cursor.execute(sql ,  (patient_id,))
        if cursor.rowcount ==0 :
            return error_response("NOT_FOUND","Patient not found", 404 )
        
        conn.commit()  # Save the update
        
        # Get the updated visits count
        cursor.execute("""
            SELECT completed_visits
            FROM patients
            WHERE patient_id = %s
        """, (patient_id,))

        result = cursor.fetchone()

        return jsonify({
            "patient_id": patient_id,
            "completed_visits": result["completed_visits"]
        }), 200

    
         

    except mysql.connector.Error:
            if conn:
                conn.rollback()
    
            return error_response(
                "SERVICE_UNAVAILABLE",
                "Database is unavailable",
                503
            )
    finally:
            if cursor:
                cursor.close()
    
            if conn and conn.is_connected():
                conn.close()
    

# ==================================================
# PATIENT PROFILE + APPOINTMENTS
# GET /api/patients/{patient_id}/appointments
# Returns the profile together with the appointment list,
# which is fetched from the Appointment Service (we never read its table).
# ==================================================

@app.route("/api/patients/<int:patient_id>/appointments", methods=["GET"])
def list_patient_appointments(patient_id):

    # 1. The patient must exist (404) - this is our own table
    profile = get_patient_profile_by_id(patient_id)
    if not profile:
        return error_response("NOT_FOUND", f"Patient {patient_id} not found", 404)

    # 2. Ask the Appointment Service for this patient's appointments
    try:
        response = requests.get(
            f"{APPOINTMENT_URL}/api/appointments",
            params={"patient_id": patient_id},
            timeout=10
        )
        appointments = response.json()

    except (requests.RequestException, ValueError):
        # down, timed out, or did not answer JSON
        return error_response(
            "SERVICE_UNAVAILABLE",
            "Appointment Service is unavailable",
            503
        )

    # Any answer other than 200 means we cannot trust the data: 503
    if response.status_code != 200 or not isinstance(appointments, list):
        return error_response(
            "SERVICE_UNAVAILABLE",
            "Appointment Service is unavailable",
            503
        )

    # 3. Profile + list in one JSON object
    result = dict(profile)
    result["appointments"] = appointments
    return jsonify(result), 200


# ==================================================
# HEALTH CHECK
# GET /health
# ==================================================

@app.route("/health", methods=["GET"])
def health():

    # Used to check whether the Patient Service is running
    return jsonify({
        "service": SERVICE_NAME,  "status": "UP"}), 200 

####### RUN the Service
if __name__ == "__main__":
    app.run(host=HOST, port=PORT, debug=False, threaded=True)
