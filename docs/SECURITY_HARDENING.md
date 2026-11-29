# DEIHS MMS Security Hardening

## Limited MySQL/MariaDB user (recommended)

Do not use `root` for the application in production/LAN deployment. Create a dedicated user with only required privileges:

```sql
CREATE USER 'deihs_mms'@'%' IDENTIFIED BY 'replace-with-strong-password';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, INDEX, ALTER, REFERENCES
  ON deihs_mms.* TO 'deihs_mms'@'%';
FLUSH PRIVILEGES;
```

Then set in `db.properties` or `db.local.properties`:

```properties
db.user=deihs_mms
db.password=replace-with-strong-password
```

Adjust host (`'deihs_mms'@'192.168.%'`) for your LAN.

## Database TLS

Enable MySQL/MariaDB TLS on the server, then set:

```properties
db.ssl=true
```

The app will use `useSSL=true&requireSSL=true`.

## LAN web portal

The embedded portal is off by default. If enabled:

- Keep it on the trusted school LAN only.
- Configure firewall to allow only required LAN hosts.
- Use HTTPS when possible:

```properties
lanWeb.https.enabled=true
lanWeb.https.keystore=/path/to/keystore.jks
lanWeb.https.password=changeit
```

The portal includes sign-in throttling, audit logging, generic errors, request size cap, CSRF tokens, and 15-minute idle session expiry.

## Email verification

Production should configure SMTP. `app.devMode=true` may only be used for local development/testing; it shows verification codes on-screen when SMTP is not configured.
