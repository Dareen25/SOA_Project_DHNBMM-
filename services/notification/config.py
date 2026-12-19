import os

# Team number T (one constant, as required by the project brief)
TEAM_NUMBER = 22

SERVICE_NAME = "notification"
HOST = "0.0.0.0"
PORT = 5005

CLINIC_NAME = f"MediBook-{TEAM_NUMBER}"

DB_CONFIG = {
    "host": os.environ.get("DB_HOST", "localhost"),
    "port": int(os.environ.get("DB_PORT", "3306")),
    "user": os.environ.get("DB_USER", "clinic_user"),
    "password": os.environ.get("DB_PASSWORD", "user"),
    "database": os.environ.get("DB_NAME", "clinic_system"),
    "connection_timeout": 3,
}

# Explanation: IPv4 loopback prevents notification's several sequential service
# lookups from exceeding upstream timeouts on Windows.
APPOINTMENT_URL = os.environ.get("APPOINTMENT_URL", "http://127.0.0.1:5001")
DOCTOR_URL = os.environ.get("DOCTOR_URL", "http://127.0.0.1:5002")
BILLING_URL = os.environ.get("BILLING_URL", "http://127.0.0.1:5003")
PATIENT_URL = os.environ.get("PATIENT_URL", "http://127.0.0.1:5004")

# Ground rule 5: every call between services uses timeout=3
REQUEST_TIMEOUT = 3
