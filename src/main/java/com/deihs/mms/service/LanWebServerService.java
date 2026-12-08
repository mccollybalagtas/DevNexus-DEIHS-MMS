package com.deihs.mms.service;

import com.deihs.mms.dao.LookupDao;
import com.deihs.mms.dao.RequestDao;
import com.deihs.mms.dao.UserDao;
import com.deihs.mms.model.*;
import com.deihs.mms.service.RequestService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsParameters;
import com.sun.net.httpserver.HttpsServer;
import org.mindrot.jbcrypt.BCrypt;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLParameters;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.prefs.Preferences;

/**
 * Small embedded LAN web server so a QR scan opens a DEIHS MMS login/landing page.
 * This is intentionally lightweight (JDK HttpServer, no extra dependencies).
 */
public final class LanWebServerService {

    public static final int DEFAULT_PORT = 8090;
    private static final Preferences PREFS = Preferences.userNodeForPackage(LanWebServerService.class);
    private static final String KEY_ENABLED = "lanWeb.enabled";
    private static final String KEY_PORT = "lanWeb.port";

    private static volatile LanWebServerService INSTANCE;

    private final UserDao userDao = new UserDao();
    private final LookupDao lookupDao = new LookupDao();
    private final RequestDao requestDao = new RequestDao();
    private final com.deihs.mms.dao.RequestDetailDao requestDetailDao = new com.deihs.mms.dao.RequestDetailDao();
    private final RequestService requestService = new RequestService();
    private final Map<String, SessionInfo> sessions = new ConcurrentHashMap<>();
    private HttpServer server;
    private int port = getConfiguredPort();

    private static final long SESSION_IDLE_MS = 15L * 60 * 1000;
    private static final long SESSION_MAX_MS = 8L * 60 * 60 * 1000;
    private static final int MAX_BODY_BYTES = 64 * 1024;
    private static final int MAX_UPLOAD_BYTES = 12 * 1024 * 1024;
    private static final int MAX_LOGIN_FAILURES = 5;
    private static final long LOGIN_LOCK_MS = 5L * 60 * 1000;
    private final Map<String, LoginAttempt> loginAttempts = new ConcurrentHashMap<>();
    private record SessionInfo(int userId, String username, String displayName, String csrf, long createdAt, long lastAccess) {
        SessionInfo touch() { return new SessionInfo(userId, username, displayName, csrf, createdAt, System.currentTimeMillis()); }
    }
    private static final class LoginAttempt { final AtomicInteger failures = new AtomicInteger(); volatile long lockedUntil; }
    private record UploadPart(String fileName, String contentType, byte[] bytes) {
        boolean hasFile() { return fileName != null && !fileName.isBlank() && bytes != null && bytes.length > 0; }
    }
    private static final class MultipartFormData {
        final Map<String, String> fields = new HashMap<>();
        final java.util.List<UploadPart> photos = new java.util.ArrayList<>();
    }

    public static LanWebServerService get() {
        if (INSTANCE == null) {
            synchronized (LanWebServerService.class) {
                if (INSTANCE == null) INSTANCE = new LanWebServerService();
            }
        }
        return INSTANCE;
    }

    private LanWebServerService() {}

    public static int getConfiguredPort() {
        return PREFS.getInt(KEY_PORT, DEFAULT_PORT);
    }

    public static void setConfiguredPort(int p) {
        PREFS.putInt(KEY_PORT, p);
    }

    public static boolean isConfiguredEnabled() {
        return PREFS.getBoolean(KEY_ENABLED, false);
    }

    public static void setConfiguredEnabled(boolean enabled) {
        PREFS.putBoolean(KEY_ENABLED, enabled);
    }

    public synchronized void start() throws IOException {
        if (server != null) return;
        port = getConfiguredPort();
        HttpServer s;
        boolean https = com.deihs.mms.config.AppConfig.getBoolean("lanWeb.https.enabled", false);
        String ksPath = com.deihs.mms.config.AppConfig.get("lanWeb.https.keystore", "");
        String ksPass = com.deihs.mms.config.AppConfig.get("lanWeb.https.password", "");
        if (https && ksPath != null && !ksPath.isBlank()) {
            try {
                HttpsServer hs = HttpsServer.create(new InetSocketAddress("0.0.0.0", port), 0);
                SSLContext sslContext = SSLContext.getInstance("TLS");
                char[] pass = ksPass == null ? new char[0] : ksPass.toCharArray();
                java.security.KeyStore ks = java.security.KeyStore.getInstance("JKS");
                try (java.io.FileInputStream fis = new java.io.FileInputStream(ksPath)) { ks.load(fis, pass); }
                KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
                kmf.init(ks, pass);
                sslContext.init(kmf.getKeyManagers(), null, null);
                hs.setHttpsConfigurator(new HttpsConfigurator(sslContext) {
                    @Override public void configure(HttpsParameters params) {
                        SSLEngine engine = sslContext.createSSLEngine();
                        params.setNeedClientAuth(false);
                        params.setCipherSuites(engine.getEnabledCipherSuites());
                        params.setProtocols(engine.getEnabledProtocols());
                    }
                });
                s = hs;
            } catch (Exception e) {
                throw new IOException("Could not start HTTPS LAN portal: " + e.getMessage(), e);
            }
        } else {
            s = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        }
        s.createContext("/", this::handleRoot);
        s.createContext("/login", this::handleLogin);
        s.createContext("/logout", this::handleLogout);
        s.createContext("/requests", this::handleRequests);
        s.createContext("/requests/new", this::handleNewRequest);
        s.createContext("/scan", this::handleScan);
        s.setExecutor(Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "deihs-lan-web");
            t.setDaemon(true);
            return t;
        }));
        s.start();
        server = s;
    }

    public synchronized void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
        sessions.clear();
    }

    public synchronized boolean isRunning() { return server != null; }
    public int getPort() { return port; }

    public String getLanUrl() {
        String ip = detectLanIp();
        boolean https = com.deihs.mms.config.AppConfig.getBoolean("lanWeb.https.enabled", false)
                && com.deihs.mms.config.AppConfig.get("lanWeb.https.keystore", "") != null
                && !com.deihs.mms.config.AppConfig.get("lanWeb.https.keystore", "").isBlank();
        return (https ? "https://" : "http://") + ip + ":" + getPort() + "/";
    }

    public static String detectLanIp() {
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
                for (InetAddress addr : Collections.list(ni.getInetAddresses())) {
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress() && addr.isSiteLocalAddress()) {
                        return addr.getHostAddress();
                    }
                }
            }
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
                for (InetAddress addr : Collections.list(ni.getInetAddresses())) {
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                        return addr.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {}
        return "127.0.0.1";
    }

    private void handleRoot(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) { send(ex, 405, "Method Not Allowed"); return; }
        SessionInfo s = session(ex);
        String next = safeNext(queryParam(ex, "next"));
        if (s != null && next != null && !"/".equals(next)) { redirect(ex, next); return; }
        sendHtml(ex, 200, page(s, null, true, "/".equals(next) ? null : next));
    }

    private void handleLogout(HttpExchange ex) throws IOException {
        String sid = cookie(ex, "DEIHS_SID");
        if (sid != null) sessions.remove(sid);
        ex.getResponseHeaders().add("Set-Cookie", "DEIHS_SID=; Path=/; Max-Age=0; HttpOnly");
        ex.getResponseHeaders().add("Location", "/");
        ex.sendResponseHeaders(302, -1);
        ex.close();
    }

    private void handleLogin(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) { send(ex, 405, "Method Not Allowed"); return; }
        String ip = clientIp(ex);
        LoginAttempt attempt = loginAttempts.computeIfAbsent(ip, k -> new LoginAttempt());
        long now = System.currentTimeMillis();
        if (attempt.lockedUntil > now) {
            auditWeb(null, "WEB_LOGIN_LOCKED", "LAN web sign-in blocked for " + ip);
            sendHtml(ex, 429, page(null, "Too many failed sign-in attempts. Please try again later.", true));
            return;
        }
        String body;
        try {
            body = readBody(ex);
        } catch (IOException ioe) {
            sendHtml(ex, 400, page(null, "The request was too large or invalid.", true));
            return;
        }
        Map<String, String> form = parseForm(body);
        String username = form.getOrDefault("username", "").trim();
        String password = form.getOrDefault("password", "");
        String otp = form.getOrDefault("otp", "").trim();
        String next = safeNext(form.getOrDefault("next", ""));
        String nextField = "/".equals(next) ? null : next;
        if (username.isEmpty() || password.isEmpty()) {
            sendHtml(ex, 200, page(null, "Enter your username and password.", true, nextField));
            return;
        }
        try {
            Optional<UserCredentials> found = userDao.findByUsername(username);
            if (found.isEmpty() || !BCrypt.checkpw(password, found.get().passwordHash())) {
                int n = attempt.failures.incrementAndGet();
                if (n >= MAX_LOGIN_FAILURES) { attempt.lockedUntil = System.currentTimeMillis() + LOGIN_LOCK_MS; attempt.failures.set(0); }
                auditWeb(found.map(f -> f.user().id()).orElse(null), "WEB_LOGIN_FAILED", "LAN web sign-in failure for " + username + " from " + ip);
                sendHtml(ex, 200, page(null, "Invalid username or password.", true, nextField));
                return;
            }
            User u = found.get().user();
            if (!u.active()) {
                auditWeb(u.id(), "WEB_LOGIN_INACTIVE", "Inactive LAN web sign-in for " + u.username() + " from " + ip);
                sendHtml(ex, 200, page(null, "Invalid username or password.", true, nextField));
                return;
            }
            if (u.twoFactorEnabled()) {
                if (otp.isEmpty()) {
                    sendHtml(ex, 200, page(null, "Enter your 6-digit 2FA code (or a recovery code).", true, nextField));
                    return;
                }
                boolean ok = com.deihs.mms.util.TwoFactorAuth.verifyTotp(u.twoFactorSecret(), otp);
                if (!ok) {
                    String updated = com.deihs.mms.util.TwoFactorAuth.consumeRecoveryCode(u.twoFactorRecovery(), otp);
                    if (updated != null) {
                        userDao.updateTwoFactorRecovery(u.id(), updated);
                        auditWeb(u.id(), "WEB_LOGIN_2FA_RECOVERY", "Used a 2FA recovery code from " + ip);
                        ok = true;
                    }
                }
                if (!ok) {
                    int n = attempt.failures.incrementAndGet();
                    if (n >= MAX_LOGIN_FAILURES) { attempt.lockedUntil = System.currentTimeMillis() + LOGIN_LOCK_MS; attempt.failures.set(0); }
                    auditWeb(u.id(), "WEB_LOGIN_2FA_FAILED", "Invalid 2FA code for " + u.username() + " from " + ip);
                    sendHtml(ex, 200, page(null, "Invalid or expired 2FA code.", true, nextField));
                    return;
                }
            }
            attempt.failures.set(0); attempt.lockedUntil = 0;
            String sid = UUID.randomUUID().toString();
            String csrf = UUID.randomUUID().toString().replace("-", "");
            sessions.put(sid, new SessionInfo(u.id(), u.username(), u.fullName(), csrf, System.currentTimeMillis(), System.currentTimeMillis()));
            auditWeb(u.id(), "WEB_LOGIN", "LAN web sign-in from " + ip + (u.twoFactorEnabled() ? " (2FA)" : ""));
            ex.getResponseHeaders().add("Set-Cookie", "DEIHS_SID=" + sid + "; Path=/; HttpOnly; SameSite=Lax");
            ex.getResponseHeaders().add("Location", next);
            ex.sendResponseHeaders(302, -1);
            ex.close();
        } catch (Exception e) {
            System.err.println("LAN web login error: " + e.getMessage());
            sendHtml(ex, 500, page(null, "Sign-in is temporarily unavailable. Please try again.", true, nextField));
        }
    }

    private static String clientIp(HttpExchange ex) {
        String h = ex.getRequestHeaders().getFirst("X-Forwarded-For");
        if (h != null && !h.isBlank()) return h.split(",")[0].trim();
        return ex.getRemoteAddress() == null || ex.getRemoteAddress().getAddress() == null
                ? "unknown" : ex.getRemoteAddress().getAddress().getHostAddress();
    }

    private void auditWeb(Integer userId, String action, String detail) {
        try {
            new com.deihs.mms.dao.AuditDao().log(userId, action, "lan_web", null, detail);
        } catch (Exception ignored) {}
    }

    private void handleRequests(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if ("/requests/view".equals(path)) { handleRequestView(ex); return; }
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) { send(ex, 405, "Method Not Allowed"); return; }
        SessionInfo s = session(ex);
        if (s == null) { redirect(ex, "/"); return; }
        try {
            Optional<User> uo = userDao.findById(s.userId());
            if (uo.isEmpty() || !uo.get().active()) { clearAndRedirect(ex); return; }
            User user = uo.get();
            String q = queryParam(ex, "q");
            String status = queryParam(ex, "status");
            String priority = queryParam(ex, "priority");
            Integer assignedTo = user.role() == Role.PERSONNEL ? user.id() : null;
            Integer requesterId = (!Permissions.canViewAllRequests(user) && user.role() == Role.STAFF) ? user.id() : null;
            // STAFF may only see their own; PERSONNEL assigned; admins/heads all.
            if (user.role() == Role.STAFF) { requesterId = user.id(); assignedTo = null; }
            if (user.role() == Role.PERSONNEL) { assignedTo = user.id(); requesterId = null; }
            var rows = requestDao.search(blankToNull(q), blankToNull(status), blankToNull(priority), assignedTo, requesterId, false);
            sendHtml(ex, 200, requestsPage(user, s.csrf(), rows, q, status, priority, null));
        } catch (Exception e) {
            System.err.println("LAN web requests error: "+e.getMessage()); sendHtml(ex, 500, errorPage("Could not load requests", "Please try again later."));
        }
    }

    private void handleNewRequest(HttpExchange ex) throws IOException {
        SessionInfo s = session(ex);
        if (s == null) { redirect(ex, "/"); return; }
        try {
            Optional<User> uo = userDao.findById(s.userId());
            if (uo.isEmpty() || !uo.get().active()) { clearAndRedirect(ex); return; }
            User user = uo.get();
            if (!Permissions.canCreateRequest(user)) {
                sendHtml(ex, 403, errorPage("Access denied", "Your account does not have permission to submit maintenance requests from the web portal."));
                return;
            }
            if ("GET".equalsIgnoreCase(ex.getRequestMethod())) {
                Map<String, String> prefill = new java.util.HashMap<>();
                String facilityId = queryParam(ex, "facilityId");
                String equipmentId = queryParam(ex, "equipmentId");
                String assetCode = queryParam(ex, "assetCode");
                String assetType = queryParam(ex, "assetType");
                if (facilityId != null) prefill.put("facilityId", facilityId);
                if (equipmentId != null) prefill.put("equipmentId", equipmentId);
                String scanMsg = null;
                if (assetCode != null && !assetCode.isBlank()) {
                    scanMsg = "Scanned " + (assetType == null ? "asset" : assetType) + " " + assetCode + ". Please complete the request details.";
                }
                sendHtml(ex, 200, newRequestPage(user, s.csrf(), prefill, null, scanMsg));
                return;
            }
            if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) { send(ex, 405, "Method Not Allowed"); return; }
            String contentType = ex.getRequestHeaders().getFirst("Content-Type");
            Map<String, String> form;
            java.io.File uploadedPhoto = null;
            java.util.List<java.io.File> extraPhotos = new java.util.ArrayList<>();
            if (contentType != null && contentType.toLowerCase(Locale.ROOT).contains("multipart/form-data")) {
                MultipartFormData mp = parseMultipart(readBodyBytes(ex, MAX_UPLOAD_BYTES), contentType);
                form = mp.fields;
                for (UploadPart part : mp.photos) {
                    if (part == null || !part.hasFile()) continue;
                    if (part.bytes().length > 10L * 1024 * 1024) {
                        if (uploadedPhoto != null) uploadedPhoto.delete();
                        for (java.io.File f : extraPhotos) f.delete();
                        sendHtml(ex, 400, newRequestPage(user, s.csrf(), form, "Photo '" + part.fileName() + "' is too large. Maximum size is 10 MB each.", null));
                        return;
                    }
                    Path tmp = Files.createTempFile("deihs-upload-", "-" + part.fileName());
                    Files.write(tmp, part.bytes());
                    java.io.File f = tmp.toFile();
                    f.deleteOnExit();
                    if (uploadedPhoto == null) uploadedPhoto = f;
                    else if (extraPhotos.size() < 4) extraPhotos.add(f); // up to 5 photos total
                }
            } else {
                form = parseForm(readBody(ex));
            }
            if (!s.csrf().equals(form.getOrDefault("_csrf", ""))) {
                if (uploadedPhoto != null) uploadedPhoto.delete();
                for (java.io.File f : extraPhotos) f.delete();
                sendHtml(ex, 403, errorPage("Session check failed", "Please reload the form and try again."));
                return;
            }
            RequestDraft draft = draftFromForm(form, uploadedPhoto);
            try {
                CreatedRequest created = requestService.submit(draft, user);
                // store extra photos (best-effort)
                for (java.io.File extra : extraPhotos) {
                    try { saveExtraAttachment(created.id(), user.id(), extra); } catch (Exception ignore) { System.err.println("LAN web extra photo save: " + ignore.getMessage()); }
                }
                if (uploadedPhoto != null) uploadedPhoto.delete();
                for (java.io.File f : extraPhotos) f.delete();
                sendHtml(ex, 200, submitSuccessPage(user, created));
            } catch (ValidationException ve) {
                if (uploadedPhoto != null) uploadedPhoto.delete();
                for (java.io.File f : extraPhotos) f.delete();
                sendHtml(ex, 400, newRequestPage(user, s.csrf(), form, ve.getMessage(), null));
            } catch (Exception e) {
                if (uploadedPhoto != null) uploadedPhoto.delete();
                for (java.io.File f : extraPhotos) f.delete();
                System.err.println("LAN web submit error: "+e.getMessage()); sendHtml(ex, 500, newRequestPage(user, s.csrf(), form, "Could not submit request. Please try again.", null));
            }
        } catch (Exception e) {
            System.err.println("LAN web form error: "+e.getMessage()); sendHtml(ex, 500, errorPage("Could not load request form", "Please try again later."));
        }
    }

    private void handleRequestView(HttpExchange ex) throws IOException {
        SessionInfo s = session(ex);
        if (s == null) { redirect(ex, "/"); return; }
        try {
            Optional<User> uo = userDao.findById(s.userId());
            if (uo.isEmpty() || !uo.get().active()) { clearAndRedirect(ex); return; }
            User user = uo.get();
            int id = parseIntObj(queryParam(ex, "id")) == null ? -1 : parseIntObj(queryParam(ex, "id"));
            RequestDetail d = id > 0 ? requestDetailDao.load(id) : null;
            if (d == null) { sendHtml(ex, 404, errorPage("Request not found", "This request does not exist or was removed.")); return; }
            // staff can only view own requests
            if (user.role() == com.deihs.mms.model.Role.STAFF && d.requesterId() != user.id()) {
                sendHtml(ex, 403, errorPage("Access denied", "You can only view your own requests.")); return;
            }
            if (user.role() == com.deihs.mms.model.Role.PERSONNEL && d.assigneeId() != null && d.assigneeId() != user.id()) {
                // allow viewing? keep simple: personnel can view assigned list anyway; deny others
            }
            java.util.List<com.deihs.mms.model.HistoryEntry> hist = requestDetailDao.history(id);
            java.util.List<com.deihs.mms.model.AttachmentEntry> atts = requestDetailDao.attachments(id);
            java.util.List<com.deihs.mms.model.CommentEntry> comments = requestDetailDao.comments(id);
            sendHtml(ex, 200, requestDetailPage(user, d, hist, atts, comments));
        } catch (Exception e) {
            System.err.println("LAN web request view error: " + e.getMessage());
            sendHtml(ex, 500, errorPage("Could not load request", "Please try again later."));
        }
    }

    private void handleAttachmentFile(HttpExchange ex) throws IOException {
        SessionInfo s = session(ex);
        if (s == null) { send(ex, 401, "Unauthorized"); return; }
        try {
            Optional<User> uo = userDao.findById(s.userId());
            if (uo.isEmpty() || !uo.get().active()) { send(ex, 401, "Unauthorized"); return; }
            User user = uo.get();
            int requestId = parseIntObj(queryParam(ex, "requestId")) == null ? -1 : parseIntObj(queryParam(ex, "requestId"));
            int attachmentId = parseIntObj(queryParam(ex, "id")) == null ? -1 : parseIntObj(queryParam(ex, "id"));
            if (requestId <= 0 || attachmentId <= 0) { send(ex, 400, "Bad request"); return; }
            RequestDetail d = requestDetailDao.load(requestId);
            if (d == null) { send(ex, 404, "Not found"); return; }
            if (user.role() == com.deihs.mms.model.Role.STAFF && d.requesterId() != user.id()) { send(ex, 403, "Forbidden"); return; }
            java.util.List<com.deihs.mms.model.AttachmentEntry> atts = requestDetailDao.attachments(requestId);
            com.deihs.mms.model.AttachmentEntry found = null;
            for (com.deihs.mms.model.AttachmentEntry a : atts) { if (a.id() == attachmentId) { found = a; break; } }
            if (found == null) { send(ex, 404, "Not found"); return; }
            java.nio.file.Path p = java.nio.file.Path.of(found.filePath());
            if (!java.nio.file.Files.exists(p)) { send(ex, 404, "File not found on server"); return; }
            String mime = found.mimeType() == null ? "application/octet-stream" : found.mimeType();
            byte[] bytes = java.nio.file.Files.readAllBytes(p);
            ex.getResponseHeaders().set("Content-Type", mime);
            ex.getResponseHeaders().set("Cache-Control", "no-store");
            ex.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
        } catch (Exception e) {
            System.err.println("LAN web attachment error: " + e.getMessage());
            send(ex, 500, "Could not load attachment");
        }
    }

    private String requestDetailPage(User user, RequestDetail d, java.util.List<com.deihs.mms.model.HistoryEntry> hist, java.util.List<com.deihs.mms.model.AttachmentEntry> atts, java.util.List<com.deihs.mms.model.CommentEntry> comments) {
        java.time.format.DateTimeFormatter dtf = java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a");
        StringBuilder b = new StringBuilder();
        b.append("<div class='topbar'><div><h1>Request ").append(esc(d.ticketNo())).append("</h1><p class='sub'>").append(esc(d.title())).append("</p></div>");
        b.append("<div class='nav'><a class='btnlink secondary' href='/requests'>Back to Requests</a><a class='btnlink secondary' href='/'>Home</a></div></div>");
        b.append("<div class='grid2'>");
        b.append("<div class='card'><div class='kicker'>Status</div><div style='display:flex;gap:8px;flex-wrap:wrap;align-items:center'><span class='pill ").append(esc(d.status())).append("'>").append(esc(d.status().replace('_',' '))).append("</span>");
        b.append("<span class='prio ").append(esc(d.priority())).append("'>Priority: ").append(esc(d.priority())).append("</span>");
        if (d.overdue()) b.append("<span class='pill CANCELLED'>OVERDUE</span>");
        if (d.slaBreached()) b.append("<span class='pill CANCELLED'>SLA BREACHED</span>");
        b.append("</div>");
        // progress tracker
        String[] steps = {"PENDING","ASSIGNED","IN_PROGRESS","COMPLETED","CLOSED"};
        int active = -1; for(int i=0;i<steps.length;i++) if(steps[i].equals(d.status())) active=i;
        b.append("<div class='timeline'>");
        for(int i=0;i<steps.length;i++){ String st=steps[i]; String cls = (i<=active?"done":"") + (i==active?" current":""); 
            b.append("<div class='step ").append(cls).append("'><div class='dot'></div><div class='step-label'>").append(esc(st.replace('_',' '))).append("</div></div>"); }
        b.append("</div></div>");
        b.append("<div class='card'><div class='kicker'>Details</div>");
        b.append(detailRow("Requester", nvl(d.requester())));
        b.append(detailRow("Assignee", nvl(d.assignee())));
        b.append(detailRow("Category", nvl(d.category())));
        b.append(detailRow("Facility", nvl(d.facility())));
        b.append(detailRow("Equipment", nvl(d.equipment())));
        b.append(detailRow("Reported", d.reportedAt()==null?"":d.reportedAt().format(dtf)));
        b.append(detailRow("Target date", d.targetDate()==null?"":d.targetDate().toString()));
        b.append(detailRow("Completed", d.completedAt()==null?"":d.completedAt().format(dtf)));
        b.append("</div></div>");
        b.append("<div class='card' style='margin-top:14px'><div class='kicker'>Description</div><p style='margin:0;white-space:pre-wrap;line-height:1.5'>").append(esc(nvl(d.description()))).append("</p>");
        if (d.resolutionNotes() != null && !d.resolutionNotes().isBlank()) b.append("<div class='kicker' style='margin-top:10px'>Resolution notes</div><p style='margin:0;white-space:pre-wrap;line-height:1.5'>").append(esc(d.resolutionNotes())).append("</p>");
        b.append("</div>");
        b.append("<div class='card' style='margin-top:14px'><div class='kicker'>Damage photos / attachments</div>");
        if (atts == null || atts.isEmpty()) {
            b.append("<p class='muted' style='margin:0'>No photo/file attached.</p>");
        } else {
            b.append("<div class='att-grid'>");
            for (com.deihs.mms.model.AttachmentEntry a : atts) {
                String mt = a.mimeType() == null ? "" : a.mimeType().toLowerCase();
                String fileUrl = "/attachments/file?requestId=" + d.id() + "&id=" + a.id();
                b.append("<div class='att-card'>");
                if (mt.startsWith("image/")) {
                    b.append("<a href='").append(fileUrl).append("' target='_blank'><img class='att-img' src='").append(fileUrl).append("' alt='").append(esc(a.fileName())).append("'></a>");
                } else {
                    b.append("<div class='att-file'>FILE</div>");
                }
                b.append("<div class='att-name'>").append(esc(a.fileName())).append("</div>");
                b.append("<div class='muted'>").append(esc(a.normalizedKind())).append(" · ").append(String.format("%.1f KB", a.fileSize()/1024.0)).append("</div>");
                b.append("<a class='btnlink secondary smallbtn' href='").append(fileUrl).append("' target='_blank'>Open</a>");
                b.append("</div>");
            }
            b.append("</div>");
        }
        b.append("</div>");
        b.append("<div class='card' style='margin-top:14px'><div class='kicker'>Status history / timeline</div>");
        if (hist == null || hist.isEmpty()) b.append("<p class='muted' style='margin:0'>No history yet.</p>");
        else {
            b.append("<div class='hist'>");
            for (com.deihs.mms.model.HistoryEntry h : hist) {
                b.append("<div class='hist-item'><div class='hist-dot'></div><div>");
                b.append("<div><strong>").append(esc(nvl(h.toStatus()))).append("</strong>");
                if (h.fromStatus() != null && !h.fromStatus().isBlank()) b.append(" <span class='muted'>(from ").append(esc(h.fromStatus())).append(")</span>");
                b.append("</div>");
                b.append("<div class='muted'>").append(esc(nvl(h.changedBy()))).append(" · ").append(h.changedAt()==null?"":esc(h.changedAt().format(dtf))).append("</div>");
                if (h.remarks() != null && !h.remarks().isBlank()) b.append("<div style='margin-top:4px'>").append(esc(h.remarks())).append("</div>");
                b.append("</div></div>");
            }
            b.append("</div>");
        }
        b.append("</div>");
        if (comments != null && !comments.isEmpty()) {
            b.append("<div class='card' style='margin-top:14px'><div class='kicker'>Comments</div>");
            for (com.deihs.mms.model.CommentEntry c : comments) {
                b.append("<div style='padding:10px 0;border-bottom:1px solid #e6eeea'><div><strong>").append(esc(nvl(c.author()))).append("</strong> <span class='muted'>").append(c.createdAt()==null?"":esc(c.createdAt().format(dtf))).append("</span></div>");
                b.append("<div style='white-space:pre-wrap;margin-top:4px'>").append(esc(nvl(c.text()))).append("</div></div>");
            }
            b.append("</div>");
        }
        return layout("DEIHS MMS - " + d.ticketNo(), false, b.toString(), null);
    }

    private static String statCard(String label, String value, String pillClass) {
        String cls = pillClass == null || pillClass.isBlank() ? "" : " " + pillClass;
        return "<div class='stat'><div class='stat-value" + (pillClass.isBlank()?"":"") + "'>" + esc(value) + "</div><div class='stat-label'>" + esc(label) + "</div></div>";
    }

    private static String detailRow(String label, String value) {
        return "<div style='display:flex;justify-content:space-between;gap:12px;padding:6px 0;border-bottom:1px solid #edf2ee'><span class='muted'>"+esc(label)+"</span><strong style='text-align:right'>"+esc(value)+"</strong></div>";
    }

    private void handleScan(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) { send(ex, 405, "Method Not Allowed"); return; }
        String type = blankToNull(queryParam(ex, "type"));
        String code = blankToNull(queryParam(ex, "code"));
        StringBuilder next = new StringBuilder("/requests/new?scan=1");
        try {
            if (code != null) {
                if ("Facility".equalsIgnoreCase(type)) {
                    Integer id = lookupDao.findFacilityIdByCode(code);
                    if (id != null) next.append("&facilityId=").append(id);
                } else if ("Equipment".equalsIgnoreCase(type)) {
                    Integer id = lookupDao.findEquipmentIdByCode(code);
                    if (id != null) next.append("&equipmentId=").append(id);
                }
            }
        } catch (Exception e) {
            System.err.println("LAN web scan resolve error: " + e.getMessage());
        }
        if (type != null) next.append("&assetType=").append(java.net.URLEncoder.encode(type, java.nio.charset.StandardCharsets.UTF_8));
        if (code != null) next.append("&assetCode=").append(java.net.URLEncoder.encode(code, java.nio.charset.StandardCharsets.UTF_8));
        String target = next.toString();
        SessionInfo s = session(ex);
        if (s == null) {
            redirect(ex, "/?next=" + java.net.URLEncoder.encode(target, java.nio.charset.StandardCharsets.UTF_8));
            return;
        }
        redirect(ex, target);
    }

    private static String safeNext(String n) {
        if (n == null || n.isBlank()) return "/";
        String v = n.trim();
        if (!v.startsWith("/") || v.startsWith("//") || v.contains("\\") || v.contains("\r") || v.contains("\n")) return "/";
        return v;
    }

    private RequestDraft draftFromForm(Map<String, String> form) {
        return draftFromForm(form, null);
    }

    private RequestDraft draftFromForm(Map<String, String> form, java.io.File photo) {
        return new RequestDraft(
                form.getOrDefault("title", ""),
                parseIntObj(form.get("categoryId")),
                parseIntObj(form.get("facilityId")),
                parseIntObj(form.get("equipmentId")),
                form.getOrDefault("priority", ""),
                form.getOrDefault("description", ""),
                parseDate(form.get("targetDate")),
                photo
        );
    }

    private static Integer parseIntObj(String v) {
        if (v == null || v.isBlank()) return null;
        try { return Integer.parseInt(v.trim()); } catch (Exception e) { return null; }
    }
    private static java.time.LocalDate parseDate(String v) {
        if (v == null || v.isBlank()) return null;
        try { return java.time.LocalDate.parse(v.trim()); } catch (Exception e) { return null; }
    }
    private static String blankToNull(String v) { return v == null || v.isBlank() ? null : v.trim(); }

    private void redirect(HttpExchange ex, String location) throws IOException {
        ex.getResponseHeaders().add("Location", location);
        ex.sendResponseHeaders(302, -1);
        ex.close();
    }
    private void clearAndRedirect(HttpExchange ex) throws IOException {
        String sid = cookie(ex, "DEIHS_SID");
        if (sid != null) sessions.remove(sid);
        ex.getResponseHeaders().add("Set-Cookie", "DEIHS_SID=; Path=/; Max-Age=0; HttpOnly");
        redirect(ex, "/");
    }
    private String queryParam(HttpExchange ex, String name) {
        String q = ex.getRequestURI().getRawQuery();
        if (q == null) return null;
        for (String pair : q.split("&")) {
            int eq = pair.indexOf('=');
            String k = eq >= 0 ? pair.substring(0, eq) : pair;
            String v = eq >= 0 ? pair.substring(eq + 1) : "";
            try {
                k = URLDecoder.decode(k, StandardCharsets.UTF_8);
                v = URLDecoder.decode(v, StandardCharsets.UTF_8);
            } catch (Exception ignored) {}
            if (name.equals(k)) return v;
        }
        return null;
    }

    private SessionInfo session(HttpExchange ex) {
        String sid = cookie(ex, "DEIHS_SID");
        if (sid == null) return null;
        SessionInfo s = sessions.get(sid);
        if (s == null) return null;
        long now = System.currentTimeMillis();
        if (now - s.createdAt() > SESSION_MAX_MS || now - s.lastAccess() > SESSION_IDLE_MS) { sessions.remove(sid); return null; }
        SessionInfo touched = s.touch();
        sessions.put(sid, touched);
        return touched;
    }

    private static String cookie(HttpExchange ex, String name) {
        for (String h : ex.getRequestHeaders().getOrDefault("Cookie", Collections.emptyList())) {
            String[] parts = h.split(";");
            for (String p : parts) {
                int eq = p.indexOf('=');
                if (eq > 0) {
                    String k = p.substring(0, eq).trim();
                    String v = p.substring(eq + 1).trim();
                    if (name.equals(k)) return v;
                }
            }
        }
        return null;
    }

    private static String readBody(HttpExchange ex) throws IOException {
        try (InputStream in = ex.getRequestBody()) {
            byte[] buf = in.readNBytes(MAX_BODY_BYTES + 1);
            if (buf.length > MAX_BODY_BYTES) {
                throw new IOException("Request body too large");
            }
            return new String(buf, StandardCharsets.UTF_8);
        }
    }

    private static byte[] readBodyBytes(HttpExchange ex, int maxBytes) throws IOException {
        try (InputStream in = ex.getRequestBody()) {
            byte[] buf = in.readNBytes(maxBytes + 1);
            if (buf.length > maxBytes) {
                throw new IOException("Request body too large");
            }
            return buf;
        }
    }

    private static MultipartFormData parseMultipart(byte[] body, String contentType) throws IOException {
        MultipartFormData out = new MultipartFormData();
        String boundary = null;
        if (contentType != null) {
            for (String part : contentType.split(";")) {
                String p = part.trim();
                if (p.toLowerCase(Locale.ROOT).startsWith("boundary=")) {
                    boundary = p.substring("boundary=".length()).trim();
                    if (boundary.startsWith("\"") && boundary.endsWith("\"") && boundary.length() > 1) {
                        boundary = boundary.substring(1, boundary.length() - 1);
                    }
                }
            }
        }
        if (boundary == null || boundary.isBlank()) throw new IOException("Missing multipart boundary");
        byte[] sep = ("--" + boundary).getBytes(StandardCharsets.ISO_8859_1);
        int pos = indexOf(body, sep, 0);
        if (pos < 0) return out;
        pos += sep.length;
        while (pos < body.length) {
            if (startsWith(body, pos, new byte[]{'-', '-' })) break;
            if (startsWith(body, pos, new byte[]{'\r', '\n'})) pos += 2;
            else if (pos < body.length && body[pos] == '\n') pos += 1;
            int headerEnd = indexOf(body, "\r\n\r\n".getBytes(StandardCharsets.ISO_8859_1), pos);
            int delim = 4;
            if (headerEnd < 0) { headerEnd = indexOf(body, "\n\n".getBytes(StandardCharsets.ISO_8859_1), pos); delim = 2; }
            if (headerEnd < 0) break;
            String headers = new String(body, pos, headerEnd - pos, StandardCharsets.ISO_8859_1);
            int dataStart = headerEnd + delim;
            int next = indexOf(body, sep, dataStart);
            if (next < 0) next = body.length;
            int dataEnd = next;
            if (dataEnd >= 2 && body[dataEnd - 2] == '\r' && body[dataEnd - 1] == '\n') dataEnd -= 2;
            else if (dataEnd >= 1 && body[dataEnd - 1] == '\n') dataEnd -= 1;

            String name = headerParam(headers, "name");
            String filename = headerParam(headers, "filename");
            String partCt = headerLine(headers, "Content-Type");
            if (name != null) {
                if (filename != null && !filename.isBlank()) {
                    byte[] bytes = dataEnd > dataStart ? java.util.Arrays.copyOfRange(body, dataStart, dataEnd) : new byte[0];
                    if (bytes.length > 0) {
                        out.photos.add(new UploadPart(sanitizeFileName(filename), partCt == null ? "application/octet-stream" : partCt.trim(), bytes));
                    }
                    out.fields.put(name, filename);
                } else {
                    String value = new String(body, dataStart, Math.max(dataStart, dataEnd) - dataStart, StandardCharsets.UTF_8);
                    out.fields.put(name, value);
                }
            }
            pos = next + sep.length;
        }
        return out;
    }

    private static String sanitizeFileName(String name) {
        String n = name == null ? "upload" : name.replace("\\", "/");
        int slash = n.lastIndexOf('/');
        if (slash >= 0) n = n.substring(slash + 1);
        n = n.replaceAll("[^A-Za-z0-9._ -]", "_").trim();
        if (n.isBlank()) n = "upload.jpg";
        return n.length() > 120 ? n.substring(n.length() - 120) : n;
    }
    private static String headerParam(String headers, String key) {
        String needle = key + "=";
        for (String line : headers.split("\\r?\\n")) {
            String lower = line.toLowerCase(Locale.ROOT);
            int i = lower.indexOf(needle.toLowerCase(Locale.ROOT));
            if (i < 0) continue;
            String v = line.substring(i + needle.length()).trim();
            if (v.startsWith("\"")) {
                int end = v.indexOf('"', 1);
                return end > 0 ? v.substring(1, end) : v.substring(1);
            }
            int semi = v.indexOf(';');
            return semi >= 0 ? v.substring(0, semi).trim() : v;
        }
        return null;
    }
    private static String headerLine(String headers, String name) {
        String prefix = name.toLowerCase(Locale.ROOT) + ":";
        for (String line : headers.split("\\r?\\n")) {
            if (line.toLowerCase(Locale.ROOT).startsWith(prefix)) return line.substring(prefix.length()).trim();
        }
        return null;
    }
    private static int indexOf(byte[] haystack, byte[] needle, int from) {
        outer: for (int i = Math.max(0, from); i <= haystack.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) if (haystack[i + j] != needle[j]) continue outer;
            return i;
        }
        return -1;
    }
    private static boolean startsWith(byte[] data, int pos, byte[] prefix) {
        if (pos + prefix.length > data.length) return false;
        for (int i = 0; i < prefix.length; i++) if (data[pos + i] != prefix[i]) return false;
        return true;
    }

    private static Map<String, String> parseForm(String body) {
        Map<String, String> map = new HashMap<>();
        if (body == null || body.isBlank()) return map;
        for (String pair : body.split("&")) {
            int eq = pair.indexOf('=');
            String k = eq >= 0 ? pair.substring(0, eq) : pair;
            String v = eq >= 0 ? pair.substring(eq + 1) : "";
            try {
                k = URLDecoder.decode(k, StandardCharsets.UTF_8);
                v = URLDecoder.decode(v, StandardCharsets.UTF_8);
            } catch (Exception ignored) {}
            map.put(k, v);
        }
        return map;
    }

    private void send(HttpExchange ex, int code, String text) throws IOException {
        byte[] b = text.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        ex.sendResponseHeaders(code, b.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(b); }
    }

    private void sendHtml(HttpExchange ex, int code, String html) throws IOException {
        byte[] b = html.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
        ex.sendResponseHeaders(code, b.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(b); }
    }

    private String page(SessionInfo s, String error, boolean narrow) { return page(s, error, narrow, null); }

    private String page(SessionInfo s, String error, boolean narrow, String next) {
        String err = error == null ? "" : "<div class='err'>" + esc(error) + "</div>";
        String body;
        if (s == null) {
            String nextInput = (next == null || next.isBlank()) ? "" : "<input type='hidden' name='next' value='" + esc(next) + "'>";
            body = ""
                    + "<h1>Sign in to DEIHS MMS</h1>"
                    + "<p class='sub'>Scan-to-open LAN portal for Dasmariñas East Integrated High School Maintenance Management System.</p>"
                    + err
                    + "<form method='post' action='/login' class='card'>"
                    + nextInput
                    + "<label>Username</label><input name='username' autocomplete='username' required>"
                    + "<label>Password</label><input name='password' type='password' autocomplete='current-password' required>"
                    + "<label>2FA code (if enabled)</label><input name='otp' inputmode='numeric' autocomplete='one-time-code' placeholder='123456 or recovery code'>"
                    + "<button type='submit'>Sign In</button>"
                    + "</form>"
                    + "<p class='hint'>This page is hosted on your school LAN by the DEIHS MMS desktop app. For full maintenance workflows, use the desktop app on the school computer.</p>";
        } else {
            int total=0,pending=0,inprog=0,completed=0,overdue=0;
            try {
                java.util.List<RequestRow> all = requestDao.search(null,null,null,null,null,false);
                total = all.size();
                for (RequestRow rr : all) {
                    String st = rr.status()==null?"":rr.status();
                    if ("PENDING".equals(st)) pending++;
                    if ("IN_PROGRESS".equals(st) || "ASSIGNED".equals(st)) inprog++;
                    if ("COMPLETED".equals(st) || "CLOSED".equals(st)) completed++;
                    if (rr.overdue()) overdue++;
                }
            } catch (Exception ignored) {}
            body = ""
                    + "<div class='topbar'><div><h1>Welcome, " + esc(s.displayName()) + "</h1>"
                    + "<p class='sub'>DEIHS MMS mobile web companion — monitor requests, submit issues, and track status on the school LAN.</p></div>"
                    + "<div class='nav'><a class='btnlink danger' href='/logout'>Sign out</a></div></div>"
                    + "<div class='stats'>"
                    + statCard("Total Requests", String.valueOf(total), "")
                    + statCard("Pending", String.valueOf(pending), "PENDING")
                    + statCard("In Progress", String.valueOf(inprog), "IN_PROGRESS")
                    + statCard("Completed", String.valueOf(completed), "COMPLETED")
                    + statCard("Overdue", String.valueOf(overdue), "CANCELLED")
                    + "</div>"
                    + "<div class='card' style='margin-top:14px'>"
                    + "<p><strong>Signed in as:</strong> " + esc(s.username()) + "</p>"
                    + "<p><strong>Portal:</strong> Connected to DEIHS MMS LAN web portal.</p>"
                    + "<div class='actions'>"
                    + "<a class='btnlink' href='/requests/new'>Submit Request</a>"
                    + "<a class='btnlink secondary' href='/requests'>View Requests</a>"
                    + "<a class='btnlink secondary' href='/requests?status=PENDING'>Pending</a>"
                    + "<a class='btnlink secondary' href='/requests?status=OVERDUE'>Overdue</a>"
                    + "</div>"
                    + "<p class='hint'>Tip: scan an asset QR to open a pre-filled request form. Use the desktop app for full admin/maintenance workflows.</p>"
                    + "</div>";
        }
        return layout("DEIHS MMS", narrow, body, errForLayout(error));
    }

    private String errForLayout(String error) { return null; }

    private String layout(String title, boolean narrow, String body, String topMessage) {
        String msg = topMessage == null ? "" : topMessage;
        return "<!doctype html><html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<title>" + esc(title) + "</title><style>"
                + ":root{--g:#16794c;--gd:#0f6a3f;--bg:#f3f8f5;--line:#dbe8e1;--ink:#153126;--muted:#5f7269;}"
                + "body{margin:0;font-family:Arial,sans-serif;background:linear-gradient(160deg,#0a7d4d 0%,#0f6a3f 45%,#0b4f31 100%);min-height:100vh;color:#123;padding:20px;box-sizing:border-box;}"
                + ".wrap{width:100%;max-width:980px;margin:0 auto;background:#fff;border-radius:18px;box-shadow:0 20px 50px rgba(0,0,0,.18);padding:28px;}"
                + ".wrap.narrow{max-width:540px;margin-top:4vh;}"
                + ".brand{display:flex;gap:12px;align-items:center;margin-bottom:18px}.seal{width:54px;height:54px;border-radius:14px;background:linear-gradient(180deg,#1a9a62,#0f6a3f);color:#fff;display:flex;align-items:center;justify-content:center;font-weight:700;font-size:22px;box-shadow:0 6px 14px rgba(15,106,63,.25);}"
                + ".kicker{font-size:12px;color:var(--gd);font-weight:700;letter-spacing:.05em;text-transform:uppercase}.school{font-size:13px;color:var(--muted)}"
                + "h1{margin:0 0 8px;font-size:30px;line-height:1.15;color:var(--ink)}.sub{margin:0 0 18px;color:#4d5b57;line-height:1.5}"
                + ".card{background:#f7faf8;border:1px solid var(--line);border-radius:14px;padding:20px;display:flex;flex-direction:column;gap:10px}"
                + "label{font-size:13px;font-weight:700;color:#234}input,select,textarea{padding:12px 13px;border-radius:10px;border:1px solid #c9d7cf;font-size:15px;width:100%;box-sizing:border-box;font-family:inherit;background:#fff}"
                + "input:focus,select:focus,textarea:focus{outline:none;border-color:#4ea77a;box-shadow:0 0 0 3px rgba(22,121,76,.10)}"
                + "textarea{min-height:120px;resize:vertical}"
                + "button,.btnlink{margin-top:6px;background:var(--g);color:#fff;border:none;border-radius:10px;padding:12px 16px;font-size:15px;font-weight:700;cursor:pointer;text-decoration:none;display:inline-block;text-align:center;transition:.15s ease}"
                + "button:hover,.btnlink:hover{background:#115f3c}.btnlink.secondary{background:#e9f3ed;color:#18543a}.btnlink.secondary:hover{background:#d7e8de}.btnlink.danger{background:#fff1f0;color:#9b1c1c;border:1px solid #f0c9c6}"
                + ".actions{display:flex;gap:10px;flex-wrap:wrap}.actions .btnlink,.actions button{margin-top:0;flex:1 1 160px}"
                + ".err{background:#fff3f2;color:#9b1c1c;border:1px solid #f1c4c0;padding:12px 14px;border-radius:10px;margin-bottom:12px;font-size:14px}"
                + ".ok{background:#edf8f1;color:#14532d;border:1px solid #cde5d6;padding:12px 14px;border-radius:10px;margin-bottom:12px;font-size:14px}"
                + ".hint{font-size:12px;color:#5b6a64;line-height:1.5;margin:12px 0 0}"
                + ".topbar{display:flex;justify-content:space-between;gap:12px;align-items:flex-start;margin-bottom:14px;flex-wrap:wrap}"
                + ".nav{display:flex;gap:8px;flex-wrap:wrap}"
                + ".pill{display:inline-block;padding:4px 8px;border-radius:999px;font-size:11px;font-weight:700;background:#e8f3ec;color:#1b5d3b}"
                + ".pill.PENDING{background:#fff4d6;color:#7a5b00}.pill.ASSIGNED{background:#e8f1ff;color:#1e4ea1}.pill.IN_PROGRESS{background:#dff5ea;color:#166534}.pill.ON_HOLD{background:#f1f1f1;color:#555}.pill.COMPLETED{background:#e8f7ee;color:#14532d}.pill.CLOSED{background:#eceff1;color:#455a64}.pill.CANCELLED{background:#feeceb;color:#991b1b}"
                + ".prio{font-size:11px;font-weight:700}.prio.CRITICAL{color:#b91c1c}.prio.HIGH{color:#b45309}.prio.MEDIUM{color:#1d4ed8}.prio.LOW{color:#4b5563}"
                + "table{width:100%;border-collapse:collapse}th,td{padding:10px 8px;border-bottom:1px solid #e3ece6;text-align:left;font-size:13px;vertical-align:top}th{font-size:12px;color:#486055;text-transform:uppercase;letter-spacing:.03em}"
                + ".muted{color:#60726a;font-size:12px}.grid2{display:grid;grid-template-columns:1fr 1fr;gap:12px}.full{grid-column:1/-1}"
                + ".stats{display:grid;grid-template-columns:repeat(5,1fr);gap:12px;margin:6px 0 0}.stat{background:#f7faf8;border:1px solid #dbe8e1;border-radius:14px;padding:16px;text-align:center}.stat-value{font-size:28px;font-weight:800;color:#153126}.stat-label{font-size:12px;color:#5f7269;margin-top:4px;font-weight:700;text-transform:uppercase;letter-spacing:.03em}"
                + ".timeline{display:flex;gap:6px;flex-wrap:wrap;margin-top:12px}.step{display:flex;align-items:center;gap:8px;background:#eef4f1;border:1px solid #dbe8e1;border-radius:999px;padding:8px 10px}.step .dot{width:10px;height:10px;border-radius:50%;background:#9bb0a5}.step.done .dot{background:#16794c}.step.current{background:#e8f7ee;border-color:#9fd0b5}.step-label{font-size:11px;font-weight:700;color:#456055}"
                + ".att-grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(180px,1fr));gap:12px;margin-top:10px}.att-card{background:#fff;border:1px solid #dce9e1;border-radius:12px;padding:10px;display:flex;flex-direction:column;gap:6px}.att-img{width:100%;height:160px;object-fit:cover;border-radius:8px;border:1px solid #e3ece6;background:#f6f8f7}.att-file{height:160px;border-radius:8px;background:#f1f5f3;display:flex;align-items:center;justify-content:center;color:#567;font-weight:700}.att-name{font-size:12px;font-weight:700;word-break:break-word}"
                + ".hist{display:flex;flex-direction:column;gap:0;margin-top:8px}.hist-item{display:flex;gap:12px;padding:10px 0;border-bottom:1px solid #edf2ee}.hist-dot{width:10px;height:10px;border-radius:50%;background:#16794c;margin-top:6px;flex:0 0 10px}"
                + ".drop{position:relative;border:2px dashed #9fceb4;background:#fff;border-radius:12px;padding:18px;min-height:92px;display:flex;align-items:center;justify-content:center;text-align:center;cursor:pointer}"
                + ".drop.drag{background:#edf8f1;border-color:#16794c}"
                + ".drop input[type=file]{position:absolute;inset:0;opacity:0;cursor:pointer;width:100%;height:100%}"
                + ".drop-main{display:flex;flex-direction:column;gap:4px;pointer-events:none}.drop-main strong{color:#18543a}"
                + ".preview{margin-top:12px;display:flex;gap:14px;align-items:flex-start;background:#fff;border:1px solid #dce9e1;border-radius:12px;padding:12px}"
                + ".preview img{width:160px;max-width:45vw;height:120px;object-fit:cover;border-radius:10px;border:1px solid #d7e5dc;background:#f3f5f4}"
                + ".preview-meta{display:flex;flex-direction:column;gap:6px;min-width:0}.file-name{font-weight:700;color:#1f3a2f;word-break:break-word}"
                + ".preview-list{display:grid;grid-template-columns:repeat(auto-fill,minmax(260px,1fr));gap:12px;margin-top:12px}"
                + ".smallbtn{padding:8px 10px;font-size:13px;margin-top:4px;align-self:flex-start}"
                + "@media(max-width:900px){.stats{grid-template-columns:repeat(2,1fr)}}"
                + "@media(max-width:720px){body{padding:12px}.wrap{padding:18px}.grid2{grid-template-columns:1fr}.full{grid-column:auto}.stats{grid-template-columns:1fr 1fr}.preview{flex-direction:column}.preview img{width:100%;max-width:100%;height:220px}table,thead,tbody,th,td,tr{display:block}thead{display:none}tr{border:1px solid #e3ece6;border-radius:10px;padding:8px;margin-bottom:10px;background:#fff}td{border:none;padding:4px 0}td::before{content:attr(data-label);display:block;font-size:11px;color:#64796f;font-weight:700;text-transform:uppercase}}"
                + "</style></head><body><div class='wrap" + (narrow ? " narrow" : "") + "'>"
                + "<div class='brand'><div class='seal'>D</div><div><div class='kicker'>DEIHS MMS</div><div class='school'>Dasmariñas East Integrated High School</div></div></div>" 
                + msg
                + body
                + "</div></body></html>";
    }

    private String requestsPage(User user, String csrf, java.util.List<RequestRow> rows, String q, String status, String priority, String message) {
        StringBuilder b = new StringBuilder();
        b.append("<div class='topbar'><div><h1>Requests</h1><p class='sub'>Mobile companion request list and status view.</p></div>");
        b.append("<div class='nav'><a class='btnlink secondary' href='/'>Home</a>");
        if (Permissions.canCreateRequest(user)) b.append("<a class='btnlink' href='/requests/new'>New Request</a>");
        b.append("<a class='btnlink danger' href='/logout'>Sign out</a></div></div>");
        if (message != null && !message.isBlank()) b.append("<div class='ok'>").append(esc(message)).append("</div>");
        b.append("<form method='get' action='/requests' class='card' style='margin-bottom:14px'><div class='grid2'>");
        b.append("<div><label>Search</label><input name='q' value='").append(esc(q == null ? "" : q)).append("' placeholder='Ticket, title, asset, requester'></div>");
        b.append("<div><label>Status</label><select name='status'>").append(option("", "All statuses", status))
                .append(option("PENDING","Pending",status)).append(option("ASSIGNED","Assigned",status))
                .append(option("IN_PROGRESS","In Progress",status)).append(option("ON_HOLD","On Hold",status))
                .append(option("COMPLETED","Completed",status)).append(option("CLOSED","Closed",status))
                .append(option("CANCELLED","Cancelled",status)).append(option("OVERDUE","Overdue",status)).append(option("SLA_BREACHED","SLA Breached",status))
                .append("</select></div>");
        b.append("<div><label>Priority</label><select name='priority'>").append(option("", "All priorities", priority))
                .append(option("CRITICAL","Critical",priority)).append(option("HIGH","High",priority))
                .append(option("MEDIUM","Medium",priority)).append(option("LOW","Low",priority))
                .append("</select></div>");
        b.append("<div style='display:flex;align-items:end'><button type='submit'>Filter</button></div>");
        b.append("</div></form>");
        b.append("<div class='card'><div class='muted'>Showing ").append(rows.size()).append(" request(s).</div>");
        if (rows.isEmpty()) {
            b.append("<p class='hint'>No requests found for the current filters.</p>");
        } else {
            b.append("<table><thead><tr><th>Ticket</th><th>Title / Asset</th><th>Status</th><th>Priority</th><th>Assignee</th><th>Reported</th><th>Action</th></tr></thead><tbody>");
            java.time.format.DateTimeFormatter dtf = java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a");
            for (RequestRow r : rows) {
                String st = r.status() == null ? "" : r.status();
                String pr = r.priority() == null ? "" : r.priority();
                String link = "/requests/view?id=" + r.id();
                b.append("<tr>");
                b.append("<td data-label='Ticket'><a href='").append(link).append("' style='color:#0f6a3f;text-decoration:none'><strong>").append(esc(r.ticketNo())).append("</strong></a>");
                if (r.overdue()) b.append(" <span class='pill CANCELLED'>OVERDUE</span>");
                if (r.slaBreached()) b.append(" <span class='pill CANCELLED'>SLA</span>");
                b.append("</td>");
                b.append("<td data-label='Title'><div><a href='").append(link).append("' style='color:#153126;text-decoration:none'><strong>").append(esc(r.title())).append("</strong></a></div><div class='muted'>")
                        .append(esc(nvl(r.asset()))).append(" · ").append(esc(nvl(r.requester()))).append("</div></td>");
                b.append("<td data-label='Status'><span class='pill ").append(esc(st)).append("'>").append(esc(st.replace('_', ' '))).append("</span></td>");
                b.append("<td data-label='Priority'><span class='prio ").append(esc(pr)).append("'>").append(esc(pr)).append("</span></td>");
                b.append("<td data-label='Assignee'>").append(esc(nvl(r.assignee()))).append("</td>");
                b.append("<td data-label='Reported'>").append(r.reportedAt() == null ? "" : esc(r.reportedAt().format(dtf))).append("</td>");
                b.append("<td data-label='Action'><a class='btnlink secondary smallbtn' href='").append(link).append("'>View</a></td>");
                b.append("</tr>");
            }
            b.append("</tbody></table>");
        }
        b.append("</div>");
        return layout("DEIHS MMS - Requests", false, b.toString(), null);
    }

    private String newRequestPage(User user, String csrf, Map<String, String> form, String error, String ok) {
        StringBuilder b = new StringBuilder();
        b.append("<div class='topbar'><div><h1>Submit Request</h1><p class='sub'>Mobile request intake for the school LAN.</p></div>");
        b.append("<div class='nav'><a class='btnlink secondary' href='/requests'>Requests</a><a class='btnlink secondary' href='/'>Home</a></div></div>");
        if (error != null && !error.isBlank()) b.append("<div class='err'>").append(esc(error)).append("</div>");
        if (ok != null && !ok.isBlank()) b.append("<div class='ok'>").append(esc(ok)).append("</div>");
        try {
            var categories = lookupDao.categories();
            var facilities = lookupDao.facilities();
            var equipment = lookupDao.equipment(null);
            b.append("<form method='post' action='/requests/new' enctype='multipart/form-data' class='card' id='reqForm'><input type='hidden' name='_csrf' value='").append(esc(csrf)).append("'>");
            b.append("<div class='grid2'>");
            b.append(fieldText("title", "Title", form.getOrDefault("title", ""), true, "full"));
            b.append(fieldSelect("categoryId", "Category", categories, form.get("categoryId"), true, ""));
            b.append(fieldSelect("facilityId", "Facility", facilities, form.get("facilityId"), false, ""));
            b.append(fieldSelect("equipmentId", "Equipment", equipment, form.get("equipmentId"), false, ""));
            b.append("<div><label>Priority</label><select name='priority' required>")
                    .append(option("", "Select priority", form.get("priority")))
                    .append(option("LOW","Low",form.get("priority"))).append(option("MEDIUM","Medium",form.get("priority")))
                    .append(option("HIGH","High",form.get("priority"))).append(option("CRITICAL","Critical",form.get("priority")))
                    .append("</select></div>");
            b.append("<div><label>Target date (optional)</label><input type='date' name='targetDate' value='").append(esc(form.getOrDefault("targetDate",""))).append("'></div>");
            b.append("<div class='full'><label>Description of issue</label><textarea name='description' required placeholder='Describe the damage/problem, location details, and when it was noticed.'>").append(esc(form.getOrDefault("description",""))).append("</textarea></div>");
            b.append("<div class='full'><label>Damage photo(s) (optional, up to 5)</label>");
            b.append("<div class='drop' id='dropZone'><input id='photoInput' type='file' name='photos' multiple accept='image/png,image/jpeg,image/gif,image/webp,capture=camera'>");
            b.append("<div class='drop-main'><strong>Drag & drop photo(s) here</strong><span class='muted'>or tap to choose/capture images (PNG/JPG/GIF/WEBP, max 10 MB each)</span></div></div>");
            b.append("<div id='previewWrap' class='preview-list' style='display:none'></div>");
            b.append("</div></div><div class='actions'><button id='submitBtn' type='submit'>Submit Request</button><a class='btnlink secondary' href='/requests'>Cancel</a></div>");
            b.append("<p class='hint'>Photos are uploaded with this request and can be reviewed in the request details page and desktop app. No photo? You can still submit.</p></form>");
            b.append("<script>(function(){const dz=document.getElementById('dropZone');const inp=document.getElementById('photoInput');const wrap=document.getElementById('previewWrap');const form=document.getElementById('reqForm');const btn=document.getElementById('submitBtn');if(!dz||!inp)return;let files=[];function render(){wrap.innerHTML='';if(!files.length){wrap.style.display='none';return;}wrap.style.display='grid';files.forEach((file,idx)=>{const mb=file.size/1048576;const card=document.createElement('div');card.className='preview';const img=document.createElement('img');img.src=URL.createObjectURL(file);img.alt=file.name;const meta=document.createElement('div');meta.className='preview-meta';meta.innerHTML='<div class=\"file-name\"></div><div class=\"muted\"></div>';meta.querySelector('.file-name').textContent=file.name;meta.querySelector('.muted').textContent=mb.toFixed(2)+' MB';const rm=document.createElement('button');rm.type='button';rm.className='btnlink secondary smallbtn';rm.textContent='Remove';rm.onclick=()=>{files.splice(idx,1);sync();render();};meta.appendChild(rm);card.appendChild(img);card.appendChild(meta);wrap.appendChild(card);});}function sync(){const dt=new DataTransfer();files.forEach(f=>dt.items.add(f));inp.files=dt.files;}function add(list){for(const f of list){if(!f.type||!f.type.startsWith('image/')){alert('Only image files are allowed.');continue;}if(f.size/1048576>10){alert(f.name+' is too large (max 10 MB).');continue;}if(files.length>=5){alert('Maximum 5 photos.');break;}files.push(f);}sync();render();}inp.addEventListener('change',()=>{add(inp.files);});['dragenter','dragover'].forEach(ev=>dz.addEventListener(ev,e=>{e.preventDefault();dz.classList.add('drag');}));['dragleave','drop'].forEach(ev=>dz.addEventListener(ev,e=>{e.preventDefault();dz.classList.remove('drag');}));dz.addEventListener('drop',e=>{if(e.dataTransfer&&e.dataTransfer.files) add(e.dataTransfer.files);});if(form&&btn){form.addEventListener('submit',()=>{btn.disabled=true;btn.textContent='Submitting...';});}})();</script>");
        } catch (Exception e) {
            b.append("<div class='err'>Could not load form options: ").append(esc(e.getMessage())).append("</div>");
        }
        return layout("DEIHS MMS - New Request", false, b.toString(), null);
    }

    private String submitSuccessPage(User user, CreatedRequest created) {
        String body = "<div class='topbar'><div><h1>Request Submitted</h1><p class='sub'>Your maintenance request was recorded.</p></div></div>"
                + "<div class='card'><div class='ok'>Request <strong>" + esc(created.ticketNo()) + "</strong> was submitted successfully.</div>"
                + "<p class='muted'>You can track status, view timeline, and see uploaded damage photos in request details.</p>"
                + "<div class='actions'><a class='btnlink' href='/requests/view?id=" + created.id() + "'>View Request</a><a class='btnlink secondary' href='/requests'>All Requests</a><a class='btnlink secondary' href='/requests/new'>Submit Another</a><a class='btnlink secondary' href='/'>Home</a></div></div>";
        return layout("DEIHS MMS - Submitted", true, body, null);
    }

    private String errorPage(String title, String detail) {
        String body = "<h1>" + esc(title) + "</h1><div class='err'>" + esc(detail == null ? "Unexpected error" : detail) + "</div><div class='actions'><a class='btnlink secondary' href='/'>Home</a></div>";
        return layout("DEIHS MMS - Error", true, body, null);
    }

    private static String option(String value, String label, String selected) {
        boolean sel = value.equalsIgnoreCase(selected == null ? "" : selected.trim());
        return "<option value='" + esc(value) + "'" + (sel ? " selected" : "") + ">" + esc(label) + "</option>";
    }

    private static String fieldText(String name, String label, String value, boolean required, String extraClass) {
        return "<div class='" + esc(extraClass) + "'><label>" + esc(label) + "</label><input name='" + esc(name) + "' value='" + esc(value == null ? "" : value) + "'" + (required ? " required" : "") + "></div>";
    }

    private String fieldSelect(String name, String label, java.util.List<LookupOption> options, String selected, boolean required, String extraClass) {
        StringBuilder b = new StringBuilder("<div class='").append(esc(extraClass)).append("'><label>").append(esc(label)).append("</label><select name='").append(esc(name)).append("'").append(required ? " required" : "").append(">");
        b.append("<option value=''>").append(required ? "Select..." : "None").append("</option>");
        for (LookupOption o : options) {
            String v = String.valueOf(o.id());
            boolean sel = v.equals(selected);
            b.append("<option value='").append(v).append("'").append(sel ? " selected" : "").append(">").append(esc(o.label())).append("</option>");
        }
        b.append("</select></div>");
        return b.toString();
    }

    private void saveExtraAttachment(int requestId, int userId, java.io.File photo) throws Exception {
        if (photo == null || !photo.isFile()) return;
        String original = photo.getName();
        String lower = original.toLowerCase(java.util.Locale.ROOT);
        boolean extOk = lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".gif") || lower.endsWith(".webp");
        if (!extOk) return;
        java.nio.file.Path dir = com.deihs.mms.config.AppConfig.attachmentDir();
        java.nio.file.Files.createDirectories(dir);
        String safe = original.replaceAll("[^A-Za-z0-9._-]", "_");
        String stored = java.util.UUID.randomUUID().toString().substring(0, 8) + "-" + safe;
        java.nio.file.Path target = dir.resolve(stored);
        java.nio.file.Files.copy(photo.toPath(), target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        String mime = java.nio.file.Files.probeContentType(target);
        if (mime == null) mime = guessMimeLocal(original);
        try (java.sql.Connection c = com.deihs.mms.db.Database.getConnection();
             java.sql.PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO attachments (request_id,file_name,file_path,file_size,mime_type,uploaded_by,attachment_kind) VALUES (?,?,?,?,?,?,?)")) {
            ps.setInt(1, requestId);
            ps.setString(2, original);
            ps.setString(3, target.toString());
            ps.setLong(4, java.nio.file.Files.size(target));
            ps.setString(5, mime);
            ps.setInt(6, userId);
            ps.setString(7, "GENERAL");
            ps.executeUpdate();
        }
    }
    private static String guessMimeLocal(String name) {
        String lower = name.toLowerCase(java.util.Locale.ROOT);
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".gif")) return "image/gif";
        if (lower.endsWith(".webp")) return "image/webp";
        return "application/octet-stream";
    }

    private static String nvl(String s) { return s == null || s.isBlank() ? "—" : s; }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;");
    }
}
