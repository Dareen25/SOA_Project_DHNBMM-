import os
from decimal import Decimal

TEAM_NUMBER = 22

SERVICE_NAME = "billing"
HOST = "127.0.0.1"
PORT = 5003

CLINIC_NAME = f"MediBook-{TEAM_NUMBER}"
BOOKING_FEE = Decimal(20 + TEAM_NUMBER)          # 42
LOYALTY_THRESHOLD = 3 + (TEAM_NUMBER % 3)        # 4
LOYALTY_RATE = Decimal("0.10")

DB_CONFIG = {
    "host": os.environ.get("DB_HOST", "localhost"),
    "port": int(os.environ.get("DB_PORT", "3306")),
    "user": os.environ.get("DB_USER", "clinic_user"),
    "password": os.environ.get("DB_PASSWORD", "user"),
    "database": os.environ.get("DB_NAME", "clinic_system"),
    "connection_timeout": 3,
}

# Explanation: direct IPv4 loopback keeps both sequential pricing lookups below
# the caller's three-second timeout on Windows.
DOCTOR_URL = os.environ.get("DOCTOR_URL", "http://127.0.0.1:5002")
PATIENT_URL = os.environ.get("PATIENT_URL", "http://127.0.0.1:5004")