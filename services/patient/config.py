
import os

TEAM_NUMBER = 22

SERVICE_NAME = "patient"
HOST = "0.0.0.0"
PORT = 5004

DB_CONFIG = {
    "host": os.environ.get("DB_HOST", "localhost"),
    "port": int(os.environ.get("DB_PORT", "3306")),
    "user": os.environ.get("DB_USER", "clinic_user"),
    "password": os.environ.get("DB_PASSWORD", "user"),
    "database": os.environ.get("DB_NAME", "clinic_system"),
    "connection_timeout": 3,
}

# Explanation: IPv4 loopback avoids slow localhost resolution that caused the
# Patient-to-Billing and Patient-to-Appointment calls to time out.
BILLING_URL = os.environ.get("BILLING_URL", "http://127.0.0.1:5003")
APPOINTMENT_URL = os.environ.get("APPOINTMENT_URL", "http://127.0.0.1:5001")

