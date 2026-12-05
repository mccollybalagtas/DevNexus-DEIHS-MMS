package com.deihs.mms.service;

import com.deihs.mms.dao.AuditDao;
import com.deihs.mms.dao.UserDao;
import com.deihs.mms.db.SchemaUpgrade;
import com.deihs.mms.model.User;
import com.deihs.mms.model.UserCredentials;
import org.mindrot.jbcrypt.BCrypt;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Authentication is the only place a password is ever compared. The role is
 * read from the database — never chosen by the user at login.
 */
public class AuthService {

    public static final int MAX_FAILED_ATTEMPTS = 5;
    public static final int LOCK_MINUTES = 15;

    private final UserDao userDao = new UserDao();
    private final AuditDao auditDao = new AuditDao();

    public static class PasswordChangeRequiredException extends AuthException {
        private final User user;
        public PasswordChangeRequiredException(User user) {
            super("You must change your password before continuing.");
            this.user = user;
        }
        public User user() { return user; }
    }

    public static class TwoFactorRequiredException extends AuthException {
        private final User user;
        public TwoFactorRequiredException(User user) {
            super("Two-factor authentication code required.");
            this.user = user;
        }
        public User user() { return user; }
    }

    public User login(String username, String password) throws AuthException, SQLException {
        return login(username, password, null);
    }

    public User login(String username, String password, String twoFactorCode)
            throws AuthException, SQLException {
        String name = username == null ? "" : username.trim();
        if (name.isEmpty() || password == null || password.isEmpty()) {
            throw new AuthException("Enter your username and password.");
        }

        // If the database was down when the application started, the upgrade
        // never ran. Now that a sign-in is possible the connection is up, so
        // retry it before any query depends on the newer columns.
        SchemaUpgrade.ensure();

        Optional<UserCredentials> found = userDao.findByUsername(name);
        if (found.isEmpty()) {
            // Same message for unknown user and wrong password: do not leak which accounts exist.
            throw new AuthException("Invalid username or password.");
        }

        UserCredentials creds = found.get();
        User user = creds.user();

        if (isLocked(user)) {
            auditDao.log(user.id(), "LOGIN_LOCKED", "USER",
                    String.valueOf(user.id()), "Sign-in blocked: account temporarily locked");
            throw new AuthException("This account is temporarily locked due to too many failed sign-in attempts. "
                    + "Try again in 15 minutes or contact the administrator.");
        }

        if (!BCrypt.checkpw(password, creds.passwordHash())) {
            userDao.recordLoginFailure(user.id(), MAX_FAILED_ATTEMPTS, LOCK_MINUTES);
            auditDao.log(user.id(), "LOGIN_FAILED", "USER",
                    String.valueOf(user.id()), "Incorrect password");
            // Re-read lock state after increment for accurate message.
            Optional<UserCredentials> after = userDao.findByUsername(name);
            if (after.isPresent() && isLocked(after.get().user())) {
                throw new AuthException("Too many failed sign-in attempts. This account is locked for 15 minutes.");
            }
            throw new AuthException("Invalid username or password.");
        }

        // Password is correct - now check status. Checking after password avoids
        // revealing account deactivation to someone who only knows the username.
        if (!user.active()) {
            throw new AuthException("This account has been deactivated. Contact the administrator.");
        }

        if (user.twoFactorEnabled()) {
            String code = twoFactorCode == null ? "" : twoFactorCode.trim();
            if (code.isEmpty()) {
                throw new TwoFactorRequiredException(user);
            }
            if (!verifyTwoFactorCode(user, code)) {
                userDao.recordLoginFailure(user.id(), MAX_FAILED_ATTEMPTS, LOCK_MINUTES);
                auditDao.log(user.id(), "LOGIN_2FA_FAILED", "USER",
                        String.valueOf(user.id()), "Invalid 2FA code");
                throw new AuthException("Invalid or expired authentication code.");
            }
        }

        userDao.clearLoginFailures(user.id());
        userDao.touchLastLogin(user.id());
        auditDao.log(user.id(), "LOGIN", "USER",
                String.valueOf(user.id()), user.twoFactorEnabled() ? "Signed in (2FA)" : "Signed in");

        User refreshed = userDao.findById(user.id()).orElse(user);
        if (refreshed.mustChangePassword()) {
            throw new PasswordChangeRequiredException(refreshed);
        }
        return refreshed;
    }

    private boolean verifyTwoFactorCode(User user, String code) throws SQLException {
        if (com.deihs.mms.util.TwoFactorAuth.verifyTotp(user.twoFactorSecret(), code)) {
            return true;
        }
        String updated = com.deihs.mms.util.TwoFactorAuth.consumeRecoveryCode(user.twoFactorRecovery(), code);
        if (updated != null) {
            userDao.updateTwoFactorRecovery(user.id(), updated);
            auditDao.log(user.id(), "LOGIN_2FA_RECOVERY", "USER",
                    String.valueOf(user.id()), "Used a 2FA recovery code");
            return true;
        }
        return false;
    }

    /** Finalizes a sign-in for an already-authenticated identity (e.g. Google + 2FA). */
    public User finalizeLogin(User user, String detail) throws AuthException, SQLException {
        if (user == null) throw new AuthException("Invalid sign-in session.");
        User current = userDao.findById(user.id()).orElse(user);
        if (!current.active()) {
            throw new AuthException("This account has been deactivated. Contact the administrator.");
        }
        userDao.clearLoginFailures(current.id());
        userDao.touchLastLogin(current.id());
        auditDao.log(current.id(), "LOGIN", "USER",
                String.valueOf(current.id()), detail == null ? "Signed in" : detail);
        User refreshed = userDao.findById(current.id()).orElse(current);
        if (refreshed.mustChangePassword()) {
            throw new PasswordChangeRequiredException(refreshed);
        }
        return refreshed;
    }

    public boolean requiresTwoFactor(User user) {
        return user != null && user.twoFactorEnabled();
    }

    public boolean verifySecondFactor(User user, String code) throws SQLException, AuthException {
        if (user == null) throw new AuthException("Invalid sign-in session.");
        User current = userDao.findById(user.id()).orElse(user);
        String c = code == null ? "" : code.trim();
        if (c.isEmpty()) throw new AuthException("Enter the 6-digit authentication code.");
        if (verifyTwoFactorCode(current, c)) {
            return true;
        }
        userDao.recordLoginFailure(current.id(), MAX_FAILED_ATTEMPTS, LOCK_MINUTES);
        auditDao.log(current.id(), "LOGIN_2FA_FAILED", "USER",
                String.valueOf(current.id()), "Invalid 2FA code");
        throw new AuthException("Invalid or expired authentication code.");
    }

    private boolean isLocked(User user) {
        LocalDateTime until = user.lockedUntil();
        return until != null && until.isAfter(LocalDateTime.now());
    }

    public static String hashPassword(String plain) {
        return BCrypt.hashpw(plain, BCrypt.gensalt(10));
    }
}
