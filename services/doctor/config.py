import os


TEAM_NUMBER = 22

SERVICE_NAME = "doctor"
HOST = "0.0.0.0"
PORT = 5002

DB_CONFIG = {
    "host": os.environ.get("DB_HOST", "localhost"),
    "port": int(os.environ.get("DB_PORT", "3306")),
    "user": os.environ.get("DB_USER", "clinic_user"),
    "password": os.environ.get("DB_PASSWORD", "user"),
    "database": os.environ.get("DB_NAME", "clinic_system"),
    "connection_timeout": 3,
}
