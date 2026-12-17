EVENT REGISTRATION SYSTEM - DEPLOYMENT PACKAGE

This package keeps the existing HTML form and Java HTTP server, with cloud-ready changes:
- Reads DB_URL, DB_USER, DB_PASSWORD and PORT from environment variables.
- Binds the HTTP server to 0.0.0.0 and Render's PORT.
- Serves frontend/index.html from the container.
- Creates the registrations table in the database selected by DB_URL.

Do not commit database passwords to GitHub. Set them as Render environment variables.

Required Render environment variables:
DB_URL = full JDBC URL from your MySQL-compatible database provider
DB_USER = database username
DB_PASSWORD = database password

The target database must be created first. The app creates only the registrations table.
The app uses these columns: id, name, dept, event, gender, registered_at.
The original event_db.sql described a different schema and was not used by the existing Java backend.

Deploy as a Docker Web Service from the repository root (where Dockerfile is located).
Choose the Free instance if available. Free services can sleep when idle and may have usage limits.
