package com.deihs.mms.controller;

import com.deihs.mms.Main;
import com.deihs.mms.model.Notification;
import com.deihs.mms.model.Role;
import com.deihs.mms.model.User;
import com.deihs.mms.service.BackupService;
import com.deihs.mms.service.NotificationService;
import com.deihs.mms.service.Permissions;
import com.deihs.mms.service.ProfileService;
import com.deihs.mms.service.Session;
import com.deihs.mms.util.AlertUtil;
import com.deihs.mms.util.Appearance;
import com.deihs.mms.util.Avatars;
import com.deihs.mms.util.FloatingWindow;
import com.deihs.mms.util.Icons;
import com.deihs.mms.util.ViewLoader;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;
import javafx.util.Duration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.prefs.Preferences;

/**
 * The application frame: sidebar navigation, top bar, and the content area
 * where each screen is loaded.
 *
 * <p>The sidebar is a hover-expanded rail: it rests at 72 px showing only the
 * crest and the nav icons, then grows to 236 px while the pointer is over it.
 * The top bar carries a three-line button that opens the account drawer and
 * the account chip, which shows a small preview on hover and opens the full
 * profile page when clicked.</p>
 */
public class ShellController {

    private static final double SIDEBAR_COLLAPSED = 72;
    private static final double SIDEBAR_EXPANDED = 236;
    private static final String DISMISS_INSTALLED = "deihs.mms.shell.dismiss";
    private static ShellController activeShell;

    @FXML private StackPane shellRoot;
    @FXML private HBox appShell;
    @FXML private VBox sidebar;
    @FXML private HBox brandBox;
    @FXML private StackPane brandLogo;
    @FXML private VBox brandText;
    @FXML private VBox menuBox;
    @FXML private VBox sideFoot;
    @FXML private Label scopeLabel;
    @FXML private Label versionLabel;
    @FXML private Button menuButton;
    @FXML private StackPane bellHolder;
    @FXML private Button bellButton;
    @FXML private Label bellBadge;
    @FXML private Label pageTitle;
    @FXML private HBox userChip;
    @FXML private StackPane avatarHolder;
    @FXML private Label userNameLabel;
    @FXML private Label userRoleLabel;
    @FXML private StackPane contentArea;
    @FXML private Region drawerScrim;
    @FXML private VBox profilePopover;
    @FXML private StackPane popoverAvatar;
    @FXML private Label popoverName;
    @FXML private Label popoverRole;
    @FXML private Label popoverEmail;
    @FXML private StackPane popoverStatusIcon;
    @FXML private Label popoverStatus;
    @FXML private VBox drawer;
    @FXML private Button drawerCloseButton;
    @FXML private StackPane drawerAvatar;
    @FXML private Label drawerName;
    @FXML private Label drawerRole;
    @FXML private Label drawerEmail;
    @FXML private Button drawerProfileButton;
    @FXML private Button drawerSettingsButton;
    @FXML private Button drawerLogoutButton;
    @FXML private Button sidebarSignOutButton;

    private final Map<String, Nav> navs = new LinkedHashMap<>();
    private final Map<String, NavRow> navRows = new LinkedHashMap<>();
    private String currentKey = "dashboard";
    private String pendingRequestStatus;
    private String pendingRequestPriority;

    private Timeline sidebarTimeline;
    private boolean sidebarExpanded;
    private PauseTransition hoverHide;
    private boolean drawerOpen;

    private static final Preferences PREFS = Preferences.userNodeForPackage(ShellController.class);

    private final NotificationService notifications = new NotificationService();
    private Timeline notificationTimer;
    private Timeline sessionGuardTimer;
    private static final long IDLE_TIMEOUT_MS = 15L * 60 * 1000;
    private final com.deihs.mms.dao.UserDao sessionUserDao = new com.deihs.mms.dao.UserDao();

    private record Nav(String key, String title, String icon) {
    }

    @FXML
    private void initialize() {
        activeShell = this;

        User user = Session.get();
        Appearance.apply(shellRoot, user);

        drawerProfileButton.setText("My profile");
        drawerSettingsButton.setText("Appearance & settings");
        drawerLogoutButton.setText("Log out");
        if (!drawerLogoutButton.getStyleClass().contains("drawer-item-danger")) {
            drawerLogoutButton.getStyleClass().add("drawer-item-danger");
        }
        if (sidebarSignOutButton != null) {
            sidebarSignOutButton.setText("Sign out");
            sidebarSignOutButton.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            sidebarSignOutButton.setAlignment(Pos.CENTER);
        }
        refreshChrome();

        drawerScrim.setOnMouseClicked(e -> closeDrawer());
        installSidebarAnimation();
        installHoverPreview();
        installSceneHandlers();

        applyFontPreference();
        refreshIdentity();
        refreshNotifications();
        buildMenu(user);
        navigate("dashboard");

        notificationTimer = new Timeline(new KeyFrame(
                Duration.seconds(45), e -> refreshNotifications()));
        notificationTimer.setCycleCount(Timeline.INDEFINITE);
        notificationTimer.play();

        sessionGuardTimer = new Timeline(new KeyFrame(Duration.seconds(30), e -> checkSessionGuard()));
        sessionGuardTimer.setCycleCount(Timeline.INDEFINITE);
        sessionGuardTimer.play();

        runBackgroundChecks();
    }

    private void runBackgroundChecks() {
        User user = Session.get();
        Task<Void> task = new Task<>() {
            @Override protected Void call() {
                try {
                    new com.deihs.mms.service.SlaService().checkAndEscalate();
                } catch (Exception e) {
                    System.err.println("SLA check failed: " + e.getMessage());
                }
                return null;
            }
        };
        task.setOnSucceeded(e -> {
            if (user != null && user.role() == com.deihs.mms.model.Role.ADMIN && BackupService.isBackupStale(7)) {
                System.err.println("Backup check: " + BackupService.backupHealthMessage(7));
            }
        });
        Thread t = new Thread(task, "deihs-bg-checks");
        t.setDaemon(true);
        t.start();
    }

    /** Keeps top-bar and drawer icons readable in light and dark themes. */
    private void refreshChrome() {
        boolean dark = shellRoot.getStyleClass().contains("theme-dark");
        String icon = dark ? "#E6EBF0" : "#33414F";
        String muted = dark ? "#9AA6B2" : "#6B7785";
        String danger = dark ? "#FF8A80" : "#B3261E";
        menuButton.setGraphic(Icons.of(Icons.MENU, 20, icon));
        if (bellButton != null) {
            bellButton.setGraphic(Icons.of(Icons.BELL, 19, icon));
        }
        drawerCloseButton.setGraphic(Icons.of(Icons.CLOSE, 18, muted));
        drawerProfileButton.setGraphic(Icons.of(Icons.PROFILE, 18, icon));
        drawerSettingsButton.setGraphic(Icons.of(Icons.SETTINGS, 18, icon));
        drawerLogoutButton.setGraphic(Icons.of(Icons.LOGOUT, 18, danger));
        if (sidebarSignOutButton != null) {
            sidebarSignOutButton.setGraphic(Icons.of(Icons.LOGOUT, 18, danger));
        }
    }

    private void applyFontPreference() {
        String size = PREFS.get("fontSize." + Session.get().id(), "default");
        shellRoot.getStyleClass().removeAll("text-large", "text-xlarge");
        if ("large".equals(size)) shellRoot.getStyleClass().add("text-large");
        if ("xlarge".equals(size)) shellRoot.getStyleClass().add("text-xlarge");
    }

    private String fontPref() {
        if (shellRoot.getStyleClass().contains("text-xlarge")) return "xlarge";
        if (shellRoot.getStyleClass().contains("text-large")) return "large";
        return "default";
    }

    // ------------------------------------------------------------------
    // Identity
    // ------------------------------------------------------------------

    /** Re-reads the session so a profile edit shows up everywhere at once. */
    private void refreshIdentity() {
        User user = Session.get();

        userNameLabel.setText(user.fullName());
        userRoleLabel.setText(user.roleName());
        Avatars.fill(avatarHolder, user, 30);
        Avatars.fill(drawerAvatar, user, 56);
        Avatars.fill(popoverAvatar, user, 44);

        String email = user.email() == null || user.email().isBlank()
                ? "No email on file" : user.email();
        drawerName.setText(user.fullName());
        drawerRole.setText(user.roleName());
        drawerEmail.setText(email);
        popoverName.setText(user.fullName());
        popoverRole.setText(user.roleName());
        popoverEmail.setText(email);

        boolean verified = user.emailVerified();
        popoverStatus.setText(verified ? "Email verified" : "Email not verified");
        popoverStatus.getStyleClass().removeAll("popover-status-ok", "popover-status-warn");
        popoverStatus.getStyleClass().add(verified ? "popover-status-ok" : "popover-status-warn");
        popoverStatusIcon.getChildren().setAll(Icons.of(
                verified ? Icons.CHECK_CIRCLE : Icons.MAIL, 15,
                verified ? "#0E6B34" : "#B7791F"));

        scopeLabel.setText(switch (user.role()) {
            case PERSONNEL -> "Showing my assigned tasks";
            case STAFF -> "Showing my own requests";
            default -> "All school records";
        });
        refreshChrome();
    }

    // ------------------------------------------------------------------
    // Sidebar
    // ------------------------------------------------------------------

    private void installSidebarAnimation() {
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(sidebar.widthProperty());
        clip.heightProperty().bind(sidebar.heightProperty());
        sidebar.setClip(clip);

        sidebar.setOnMouseEntered(e -> setSidebarExpanded(true));
        sidebar.setOnMouseExited(e -> setSidebarExpanded(false));
    }

    private void setSidebarExpanded(boolean expand) {
        if (sidebarExpanded == expand) {
            return;
        }
        sidebarExpanded = expand;

        if (sidebarTimeline != null) {
            sidebarTimeline.stop();
        }
        sidebarTimeline = new Timeline(new KeyFrame(
                Duration.millis(expand ? 200 : 180),
                new KeyValue(sidebar.prefWidthProperty(),
                        expand ? SIDEBAR_EXPANDED : SIDEBAR_COLLAPSED,
                        Interpolator.EASE_BOTH)));
        sidebarTimeline.play();

        if (sidebarSignOutButton != null) {
            sidebarSignOutButton.setContentDisplay(expand ? ContentDisplay.LEFT : ContentDisplay.GRAPHIC_ONLY);
            sidebarSignOutButton.setAlignment(expand ? Pos.CENTER_LEFT : Pos.CENTER);
        }
    }

    /**
     * Fades a label in step with the sidebar width. Below roughly 100 px the
     * text is fully transparent, above 166 px it is fully visible, and the
     * space between gives the expand animation a soft reveal.
     */
    private void bindSidebarReveal(Node node) {
        node.opacityProperty().bind(Bindings.createDoubleBinding(() -> {
            double width = sidebar.getPrefWidth();
            return Math.max(0, Math.min(1, (width - 96) / 70.0));
        }, sidebar.prefWidthProperty()));
    }

    // ------------------------------------------------------------------
    // Navigation
    // ------------------------------------------------------------------

    private void buildMenu(User user) {
        bindSidebarReveal(brandText);
        bindSidebarReveal(sideFoot);

        for (Nav nav : navFor(user)) {
            navs.put(nav.key(), nav);
            NavRow row = new NavRow(nav);
            navRows.put(nav.key(), row);
            menuBox.getChildren().add(row.node);
        }
    }

    private List<Nav> navFor(User u) {
        List<Nav> list = new ArrayList<>();
        list.add(new Nav("dashboard", "Dashboard", Icons.DASHBOARD));

        if (u.role() == Role.PERSONNEL) {
            list.add(new Nav("tasks", "My Tasks", Icons.TASKS));
        } else {
            list.add(new Nav("requests", "Requests", Icons.REQUESTS));
        }

        if (Permissions.canManageFacilities(u)) {
            list.add(new Nav("facilities", "Facilities", Icons.FACILITIES));
        }
        if (Permissions.canManageEquipment(u)) {
            list.add(new Nav("equipment", "Equipment", Icons.EQUIPMENT));
        }
        if (u.role() != Role.STAFF) {
            list.add(new Nav("schedules", "Schedules", Icons.SCHEDULES));
        }
        if (u.role() == Role.ADMIN || u.role() == Role.MAINT_HEAD || u.role() == Role.PERSONNEL) {
            list.add(new Nav("workload", "Workload", Icons.CALENDAR));
        }
        if (Permissions.canManageParts(u)) {
            list.add(new Nav("parts", "Parts", Icons.PARTS));
        }
        if (Permissions.canManageUsers(u)) {
            list.add(new Nav("users", "Users", Icons.USERS));
        }
        if (Permissions.canViewReports(u)) {
            list.add(new Nav("reports", "Reports", Icons.REPORTS));
        }
        if (Permissions.canViewAuditLog(u)) {
            list.add(new Nav("audit", "Audit Log", Icons.AUDIT));
        }
        return list;
    }

    public void navigate(String key) {
        pendingRequestStatus = null;
        pendingRequestPriority = null;
        Nav nav = navs.get(key);
        if (nav == null) {
            return;
        }
        currentKey = key;
        pageTitle.setText(nav.title());
        setActiveNav(key);
        contentArea.getChildren().setAll(loadView(nav));
    }

    public void navigateToRequests(String status, String priority) {
        pendingRequestStatus = status;
        pendingRequestPriority = priority;
        String key = Session.get() != null && Session.get().role() == Role.PERSONNEL ? "tasks" : "requests";
        Nav nav = navs.get(key);
        if (nav == null) {
            navigate("requests");
            return;
        }
        currentKey = key;
        pageTitle.setText(nav.title());
        setActiveNav(key);
        contentArea.getChildren().setAll(loadView(nav));
    }

    private void setActiveNav(String key) {
        navRows.forEach((rowKey, row) -> row.setActive(rowKey.equals(key)));
    }

    private Node loadView(Nav nav) {
        if ("dashboard".equals(nav.key())) {
            try {
                FXMLLoader loader = ViewLoader.loader("/com/deihs/mms/view/DashboardView.fxml");
                Parent view = loader.load();
                DashboardController controller = loader.getController();
                controller.setNavigator(this::navigate);
                controller.setRequestNavigator(this::navigateToRequests);
                return view;
            } catch (IOException | RuntimeException e) {
                return errorView(nav.title(), e);
            }
        }
        if ("requests".equals(nav.key()) || "tasks".equals(nav.key())) {
            try {
                FXMLLoader loader = ViewLoader.loader("/com/deihs/mms/view/RequestsView.fxml");
                Parent view = loader.load();
                RequestsController controller = loader.getController();
                controller.setOpenRequestHandler(id -> openRequest(nav, id));
                if (pendingRequestStatus != null || pendingRequestPriority != null) {
                    controller.applyPresetFilter(pendingRequestStatus, pendingRequestPriority);
                    pendingRequestStatus = null;
                    pendingRequestPriority = null;
                }
                return view;
            } catch (IOException | RuntimeException e) {
                return errorView(nav.title(), e);
            }
        }
        if ("facilities".equals(nav.key())) {
            try {
                FXMLLoader loader = ViewLoader.loader("/com/deihs/mms/view/FacilitiesView.fxml");
                Parent view = loader.load();
                return view;
            } catch (IOException | RuntimeException e) {
                return errorView(nav.title(), e);
            }
        }
        if ("users".equals(nav.key())) {
            try {
                FXMLLoader loader = ViewLoader.loader("/com/deihs/mms/view/UsersView.fxml");
                Parent view = loader.load();
                return view;
            } catch (IOException | RuntimeException e) {
                return errorView(nav.title(), e);
            }
        }
        if ("equipment".equals(nav.key())) {
            try {
                FXMLLoader loader = ViewLoader.loader("/com/deihs/mms/view/EquipmentView.fxml");
                Parent view = loader.load();
                return view;
            } catch (IOException | RuntimeException e) {
                return errorView(nav.title(), e);
            }
        }
        if ("schedules".equals(nav.key())) {
            try {
                FXMLLoader loader = ViewLoader.loader("/com/deihs/mms/view/SchedulesView.fxml");
                Parent view = loader.load();
                return view;
            } catch (IOException | RuntimeException e) {
                return errorView(nav.title(), e);
            }
        }
        if ("parts".equals(nav.key())) {
            try {
                FXMLLoader loader = ViewLoader.loader("/com/deihs/mms/view/PartsView.fxml");
                Parent view = loader.load();
                return view;
            } catch (IOException | RuntimeException e) {
                return errorView(nav.title(), e);
            }
        }
        if ("audit".equals(nav.key())) {
            try {
                FXMLLoader loader = ViewLoader.loader("/com/deihs/mms/view/AuditLogView.fxml");
                Parent view = loader.load();
                return view;
            } catch (IOException | RuntimeException e) {
                return errorView(nav.title(), e);
            }
        }
        if ("reports".equals(nav.key())) {
            try {
                FXMLLoader loader = ViewLoader.loader("/com/deihs/mms/view/ReportsView.fxml");
                Parent view = loader.load();
                // The report page is taller than a 640 px-high window, so put it
                // in the same scrolling frame the dashboard uses. Without this
                // the VBox forces the shell past the window and clips the top bar.
                ScrollPane scroll = new ScrollPane(view);
                scroll.setFitToWidth(true);
                scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
                scroll.getStyleClass().add("page-scroll");
                scroll.setMaxWidth(Double.MAX_VALUE);
                scroll.setMaxHeight(Double.MAX_VALUE);
                return scroll;
            } catch (IOException | RuntimeException e) {
                return errorView(nav.title(), e);
            }
        }
        if ("workload".equals(nav.key())) {
            try {
                FXMLLoader loader = ViewLoader.loader("/com/deihs/mms/view/WorkloadView.fxml");
                Parent view = loader.load();
                WorkloadController controller = loader.getController();
                controller.setOpenRequestHandler(id -> openRequest(nav, id));
                return view;
            } catch (IOException | RuntimeException e) {
                return errorView(nav.title(), e);
            }
        }
        return placeholder(nav);
    }

    /**
     * Replaces the list with the detail screen. Back re-navigates to the list
     * key so the rows are rebuilt from fresh data instead of holding a stale
     * controller in memory.
     */
    private void openRequest(Nav nav, int requestId) {
        try {
            FXMLLoader loader = ViewLoader.loader("/com/deihs/mms/view/RequestDetailView.fxml");
            Parent view = loader.load();
            RequestDetailController controller = loader.getController();
            controller.setBackHandler(() -> navigate(nav.key()));
            controller.show(requestId);
            contentArea.getChildren().setAll(view);
        } catch (IOException | RuntimeException e) {
            contentArea.getChildren().setAll(errorView(nav.title(), e));
        }
    }

    // ------------------------------------------------------------------
    // Profile page
    // ------------------------------------------------------------------

    private void showProfile() {
        hidePopover();
        if (drawerOpen) {
            closeDrawer();
        }
        currentKey = "profile";
        pageTitle.setText("My profile");
        setActiveNav("");
        try {
            FXMLLoader loader = ViewLoader.loader("/com/deihs/mms/view/ProfileView.fxml");
            Parent view = loader.load();
            ProfileController controller = loader.getController();
            controller.setOnProfileChanged(this::refreshIdentity);
            contentArea.getChildren().setAll(view);
        } catch (IOException | RuntimeException e) {
            contentArea.getChildren().setAll(errorView("My profile", e));
        }
    }

    // ------------------------------------------------------------------
    // Account drawer
    // ------------------------------------------------------------------

    @FXML
    private void onOpenDrawer() {
        hidePopover();
        refreshIdentity();
        drawerOpen = true;

        drawerScrim.setVisible(true);
        drawerScrim.setManaged(true);
        drawerScrim.setOpacity(0);
        FadeTransition scrimIn = new FadeTransition(Duration.millis(180), drawerScrim);
        scrimIn.setToValue(1);
        scrimIn.play();

        drawer.setVisible(true);
        drawer.setManaged(true);
        drawer.toFront();
        drawer.setTranslateX(340);
        TranslateTransition slide = new TranslateTransition(Duration.millis(230), drawer);
        slide.setToX(0);
        slide.setInterpolator(Interpolator.EASE_OUT);
        slide.play();
    }

    private void closeDrawer() {
        if (!drawerOpen) {
            return;
        }
        drawerOpen = false;

        TranslateTransition slide = new TranslateTransition(Duration.millis(180), drawer);
        slide.setToX(340);
        slide.setInterpolator(Interpolator.EASE_IN);
        slide.setOnFinished(e -> {
            drawer.setVisible(false);
            drawer.setManaged(false);
        });
        slide.play();

        FadeTransition scrimOut = new FadeTransition(Duration.millis(160), drawerScrim);
        scrimOut.setToValue(0);
        scrimOut.setOnFinished(e -> {
            drawerScrim.setVisible(false);
            drawerScrim.setManaged(false);
        });
        scrimOut.play();
    }

    @FXML
    private void onCloseDrawer() {
        closeDrawer();
    }

    @FXML
    private void onOpenProfileFromDrawer() {
        showProfile();
    }

    @FXML
    private void onOpenProfileFromPopover() {
        showProfile();
    }

    // ------------------------------------------------------------------
    // Hover preview
    // ------------------------------------------------------------------

    private void installHoverPreview() {
        hoverHide = new PauseTransition(Duration.millis(220));
        hoverHide.setOnFinished(e -> hidePopover());

        userChip.setOnMouseEntered(e -> {
            if (drawerOpen) {
                return;
            }
            hoverHide.stop();
            showPopover();
        });
        userChip.setOnMouseExited(e -> scheduleHide());
        profilePopover.setOnMouseEntered(e -> hoverHide.stop());
        profilePopover.setOnMouseExited(e -> scheduleHide());
        userChip.setOnMouseClicked(e -> showProfile());
    }

    private void scheduleHide() {
        hoverHide.playFromStart();
    }

    private void showPopover() {
        if (profilePopover.isVisible()) {
            return;
        }
        refreshIdentity();
        profilePopover.setVisible(true);
        profilePopover.setManaged(true);
        profilePopover.toFront();
        profilePopover.setOpacity(0);
        profilePopover.setTranslateY(-6);

        FadeTransition fade = new FadeTransition(Duration.millis(140), profilePopover);
        fade.setToValue(1);
        fade.play();

        TranslateTransition slide = new TranslateTransition(Duration.millis(160), profilePopover);
        slide.setToY(0);
        slide.setInterpolator(Interpolator.EASE_OUT);
        slide.play();
    }

    private void hidePopover() {
        if (hoverHide != null) {
            hoverHide.stop();
        }
        profilePopover.setVisible(false);
        profilePopover.setManaged(false);
    }

    // ------------------------------------------------------------------
    // Scene-wide dismissal
    // ------------------------------------------------------------------

    private void installSceneHandlers() {
        Platform.runLater(() -> {
            Scene scene = shellRoot.getScene();
            if (scene == null || scene.getProperties().containsKey(DISMISS_INSTALLED)) {
                return;
            }
            scene.getProperties().put(DISMISS_INSTALLED, Boolean.TRUE);

            scene.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
                Session.touch();
                ShellController shell = activeShell;
                if (shell != null) {
                    shell.handleScenePress(event);
                }
            });
            scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
                Session.touch();
                ShellController shell = activeShell;
                if (shell != null && event.getCode() == KeyCode.ESCAPE) {
                    shell.handleEscape();
                }
            });
        });
    }

    private void handleScenePress(MouseEvent event) {
        if (!profilePopover.isVisible()) {
            return;
        }
        Object target = event.getTarget();
        if (!(target instanceof Node node)
                || (!isInside(node, profilePopover) && !isInside(node, userChip))) {
            hidePopover();
        }
    }

    private void handleEscape() {
        if (drawerOpen) {
            closeDrawer();
        } else {
            hidePopover();
        }
    }

    private static boolean isInside(Node node, Node ancestor) {
        Node cursor = node;
        while (cursor != null) {
            if (cursor == ancestor) {
                return true;
            }
            cursor = cursor.getParent();
        }
        return false;
    }

    // ------------------------------------------------------------------
    // Notification centre
    // ------------------------------------------------------------------

    private void refreshNotifications() {
        User user = Session.get();
        if (user == null || bellBadge == null) {
            return;
        }
        int count = notifications.unreadCount(user.id());
        boolean show = count > 0;
        bellBadge.setText(count > 99 ? "99+" : String.valueOf(count));
        bellBadge.setVisible(show);
        bellBadge.setManaged(show);
    }

    @FXML
    private void onOpenNotifications() {
        if (drawerOpen) {
            closeDrawer();
        }
        hidePopover();

        User user = Session.get();
        if (user == null) {
            return;
        }

        Dialog<ButtonType> dialog = new Dialog<>();
        Window owner = shellRoot.getScene() == null ? null : shellRoot.getScene().getWindow();
        if (owner != null) {
            dialog.initOwner(owner);
        }
        dialog.setTitle("Notifications");
        ButtonType close = new ButtonType("Close", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().add(close);
        ViewLoader.applyAppStyles(dialog.getDialogPane());
        dialog.getDialogPane().getStyleClass().addAll(shellRoot.getStyleClass());
        dialog.getDialogPane().setPrefWidth(540);

        Label heading = new Label("Notifications");
        heading.getStyleClass().add("page-h1");

        Button markAll = new Button("Mark all as read");
        markAll.getStyleClass().add("btn-ghost");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(10, heading, spacer, markAll);
        header.setAlignment(Pos.CENTER_LEFT);

        VBox list = new VBox(8);
        list.setPadding(new Insets(2));

        Runnable reload = () -> {
            list.getChildren().clear();
            List<Notification> items = notifications.recent(user.id(), 40);
            if (items.isEmpty()) {
                Label empty = new Label("You're all caught up.");
                empty.getStyleClass().add("empty-text");
                empty.setPadding(new Insets(24));
                list.getChildren().add(empty);
            } else {
                for (Notification item : items) {
                    list.getChildren().add(notificationRow(dialog, item));
                }
            }
            markAll.setDisable(notifications.unreadCount(user.id()) == 0);
        };
        reload.run();

        ScrollPane scroll = new ScrollPane(list);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setPrefViewportHeight(400);
        scroll.getStyleClass().add("page-scroll");

        VBox content = new VBox(12, header, scroll);
        content.setPadding(new Insets(2, 4, 2, 4));
        dialog.getDialogPane().setContent(content);

        markAll.setOnAction(e -> {
            notifications.markAllRead(user.id());
            refreshNotifications();
            reload.run();
        });

        dialog.showAndWait();
        refreshNotifications();
    }

    private Node notificationRow(Dialog<?> dialog, Notification item) {
        Region dot = new Region();
        dot.getStyleClass().add("notif-dot");
        dot.setMinSize(8, 8);
        dot.setPrefSize(8, 8);
        dot.setMaxSize(8, 8);
        dot.setVisible(!item.read());
        dot.setManaged(!item.read());

        Label title = new Label(item.title());
        title.getStyleClass().add("notif-title");
        title.setWrapText(true);

        Label message = new Label(item.message());
        message.getStyleClass().add("notif-message");
        message.setWrapText(true);

        Label time = new Label(relativeTime(item.createdAt()));
        time.getStyleClass().add("notif-time");

        VBox text = new VBox(3, title, message, time);
        HBox.setHgrow(text, Priority.ALWAYS);

        HBox row = new HBox(10, dot, text);
        row.getStyleClass().add("notif-row");
        row.setAlignment(Pos.TOP_LEFT);
        if (!item.read()) {
            row.getStyleClass().add("notif-unread");
        }

        row.setOnMouseClicked(e -> {
            notifications.markRead(item.id(), Session.get().id());
            refreshNotifications();
            dialog.close();
            if (item.isRequestLink()) {
                openNotificationRequest(item.linkId());
            }
        });
        return row;
    }

    private void openNotificationRequest(int requestId) {
        String key = navs.containsKey("requests") ? "requests" : "tasks";
        Nav nav = navs.get(key);
        if (nav == null) {
            return;
        }
        navigate(key);
        openRequest(nav, requestId);
    }

    private static String relativeTime(LocalDateTime createdAt) {
        if (createdAt == null) {
            return "";
        }
        java.time.Duration age = java.time.Duration.between(createdAt, LocalDateTime.now());
        long minutes = age.toMinutes();
        if (minutes < 1) {
            return "Just now";
        }
        if (minutes < 60) {
            return minutes + "m ago";
        }
        long hours = age.toHours();
        if (hours < 24) {
            return hours + "h ago";
        }
        long days = age.toDays();
        if (days < 7) {
            return days + "d ago";
        }
        return createdAt.toLocalDate().toString();
    }

    // ------------------------------------------------------------------
    // Floating appearance & settings panel
    // ------------------------------------------------------------------

    private static final String PREF_SETTINGS_X = "settingsWindow.x";
    private static final String PREF_SETTINGS_Y = "settingsWindow.y";

    private Stage settingsStage;

    /**
     * Opens the appearance and settings form in its own floating window.
     *
     * <p>The window is non-modal and undecorated: the header is the drag
     * handle, so the panel can sit anywhere on screen while the rest of the
     * system stays usable. Theme, density and text-size choices preview live.
     * Save writes them to the account; Cancel or Escape restores the look
     * that was active before the panel opened.</p>
     */
    @FXML
    private void onOpenSettings() {
        if (drawerOpen) {
            closeDrawer();
        }
        if (settingsStage != null && settingsStage.isShowing()) {
            settingsStage.toFront();
            settingsStage.requestFocus();
            return;
        }

        User user = Session.get();
        Window owner = shellRoot.getScene() == null ? null : shellRoot.getScene().getWindow();

        Stage stage = new Stage();
        if (owner != null) {
            stage.initOwner(owner);
        }
        stage.initModality(Modality.NONE);
        stage.setTitle("Appearance & settings");
        boolean translucent = true;
        try {
            stage.initStyle(StageStyle.TRANSPARENT);
        } catch (RuntimeException ex) {
            translucent = false;
            stage.initStyle(StageStyle.UNDECORATED);
        }

        ComboBox<String> themeBox = new ComboBox<>();
        themeBox.getItems().addAll("Green (school)", "Navy blue", "Dark");
        themeBox.getStyleClass().add("combo-input");
        themeBox.setMaxWidth(Double.MAX_VALUE);
        themeBox.getSelectionModel().select(themeIndex(user.themeOrDefault()));

        ComboBox<String> densityBox = new ComboBox<>();
        densityBox.getItems().addAll("Comfortable", "Compact");
        densityBox.getStyleClass().add("combo-input");
        densityBox.setMaxWidth(Double.MAX_VALUE);
        densityBox.getSelectionModel().select(
                "compact".equals(user.densityOrDefault()) ? 1 : 0);

        ComboBox<String> fontSizeBox = new ComboBox<>();
        fontSizeBox.getItems().addAll("Default", "Large", "Extra large");
        fontSizeBox.getStyleClass().add("combo-input");
        fontSizeBox.setMaxWidth(Double.MAX_VALUE);
        fontSizeBox.getSelectionModel().select(switch (fontPref()) {
            case "large" -> 1;
            case "xlarge" -> 2;
            default -> 0;
        });

        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(12);
        grid.add(new Label("Theme"), 0, 0);
        grid.add(themeBox, 1, 0);
        grid.add(new Label("Density"), 0, 1);
        grid.add(densityBox, 1, 1);
        grid.add(new Label("Text size"), 0, 2);
        grid.add(fontSizeBox, 1, 2);

        ColumnConstraints labelColumn = new ColumnConstraints();
        labelColumn.setMinWidth(80);
        ColumnConstraints fieldColumn = new ColumnConstraints();
        fieldColumn.setHgrow(Priority.ALWAYS);
        fieldColumn.setMinWidth(220);
        grid.getColumnConstraints().addAll(labelColumn, fieldColumn);

        Label hint = new Label("Themes change the sidebar and accent colours. "
                + "Compact density tightens tables, cards and spacing.");
        hint.getStyleClass().add("form-hint");
        hint.setWrapText(true);
        hint.setMaxWidth(380);

        VBox content = new VBox(12, grid, hint);
        content.setPadding(new Insets(8, 12, 12, 12));
        content.getChildren().add(buildTwoFactorSection(stage, user));
        if (Permissions.canManageUsers(user)) {
            content.getChildren().add(buildBackupSection(stage));
            content.getChildren().add(buildSlaSection(stage));
            content.getChildren().add(buildHighCostApprovalSection(stage));
            content.getChildren().add(buildLanWebSection(stage));
        }
        if (user.role() == com.deihs.mms.model.Role.ADMIN || user.role() == com.deihs.mms.model.Role.MAINT_HEAD) {
            content.getChildren().add(buildChecklistTemplatesSection(stage));
            content.getChildren().add(buildDigestSection(stage));
        }
        double viewportHeight = settingsViewportHeight();
        boolean hasAdminSections = Permissions.canManageUsers(user)
                || user.role() == com.deihs.mms.model.Role.ADMIN
                || user.role() == com.deihs.mms.model.Role.MAINT_HEAD;
        if (!hasAdminSections) {
            // Staff only see the three appearance fields; keep the panel
            // compact instead of padding it with empty rail space.
            viewportHeight = Math.min(300, viewportHeight);
        }

        VBox panel = new VBox();
        panel.getStyleClass().add("settings-panel");
        panel.setPrefWidth(560);
        panel.setMinWidth(420);
        panel.setMaxWidth(Double.MAX_VALUE);
        panel.setMinHeight(320);
        panel.setMaxHeight(Double.MAX_VALUE);
        if (!translucent) {
            panel.getStyleClass().add("settings-panel-opaque");
        }

        Label panelTitle = new Label("Appearance & settings");
        panelTitle.getStyleClass().add("settings-panel-title");
        Label panelSubtitle = new Label("Personalise your workspace \u00b7 drag header to move, edges to resize");
        panelSubtitle.getStyleClass().add("settings-panel-subtitle");
        VBox panelTitles = new VBox(2, panelTitle, panelSubtitle);
        HBox.setHgrow(panelTitles, Priority.ALWAYS);

        Button closeButton = new Button();
        closeButton.setGraphic(Icons.of(Icons.CLOSE, 15, "#FFFFFF"));
        closeButton.getStyleClass().add("settings-panel-close");
        closeButton.setTooltip(new Tooltip("Close (Esc)"));
        closeButton.setFocusTraversable(false);

        HBox header = new HBox(12, panelTitles, closeButton);
        header.getStyleClass().add("settings-panel-header");
        header.setAlignment(Pos.CENTER_LEFT);
        header.setCursor(Cursor.OPEN_HAND);

        ScrollPane scroll = scrollWrap(content, 520, viewportHeight);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        Button cancelButton = new Button("Cancel");
        cancelButton.getStyleClass().addAll("btn-ghost", "settings-panel-cancel");
        Button saveButton = new Button("Save");
        saveButton.getStyleClass().addAll("btn-primary", "settings-panel-save");
        saveButton.setDefaultButton(true);

        Region footerSpacer = new Region();
        HBox.setHgrow(footerSpacer, Priority.ALWAYS);
        HBox footer = new HBox(10, footerSpacer, cancelButton, saveButton);
        footer.getStyleClass().add("settings-panel-footer");
        footer.setAlignment(Pos.CENTER_RIGHT);

        panel.getChildren().addAll(header, scroll, footer);

        // Keep the floating panel dressed in the same theme, density and text
        // size as the shell while the preview changes live.
        Runnable syncPanelTheme = () -> {
            panel.getStyleClass().removeIf(c -> c.startsWith("theme-")
                    || "density-compact".equals(c)
                    || "text-large".equals(c)
                    || "text-xlarge".equals(c));
            for (String cls : List.of("theme-green", "theme-navy", "theme-dark",
                    "density-compact", "text-large", "text-xlarge")) {
                if (shellRoot.getStyleClass().contains(cls)) {
                    panel.getStyleClass().add(cls);
                }
            }
        };

        Runnable preview = () -> {
            Appearance.apply(shellRoot, themeKey(themeBox.getValue()), densityKey(densityBox.getValue()));
            shellRoot.getStyleClass().removeAll("text-large", "text-xlarge");
            String fs = switch (fontSizeBox.getSelectionModel().getSelectedIndex()) {
                case 1 -> "large";
                case 2 -> "xlarge";
                default -> "default";
            };
            if ("large".equals(fs)) shellRoot.getStyleClass().add("text-large");
            if ("xlarge".equals(fs)) shellRoot.getStyleClass().add("text-xlarge");
            syncPanelTheme.run();
            refreshChrome();
        };
        themeBox.valueProperty().addListener((obs, old, value) -> preview.run());
        densityBox.valueProperty().addListener((obs, old, value) -> preview.run());
        fontSizeBox.valueProperty().addListener((obs, old, value) -> preview.run());

        String originalFont = fontPref();

        Runnable closePanel = () -> {
            rememberSettingsStagePosition(settingsStage);
            stage.close();
        };

        Runnable cancel = () -> {
            Appearance.apply(shellRoot, user.themeOrDefault(), user.densityOrDefault());
            PREFS.put("fontSize." + user.id(), originalFont);
            applyFontPreference();
            refreshChrome();
            closePanel.run();
        };

        Runnable save = () -> {
            String theme = themeKey(themeBox.getValue());
            String density = densityKey(densityBox.getValue());
            String fs = switch (fontSizeBox.getSelectionModel().getSelectedIndex()) {
                case 1 -> "large";
                case 2 -> "xlarge";
                default -> "default";
            };
            try {
                User updated = new ProfileService().savePreferences(user, theme, density);
                PREFS.put("fontSize." + user.id(), fs);
                Appearance.apply(shellRoot, updated);
                applyFontPreference();
                refreshIdentity();
                refreshChrome();
                closePanel.run();
            } catch (SQLException e) {
                // Keep the panel open with the chosen preview so the user can
                // retry without losing their selections.
                AlertUtil.error(stage, "Settings",
                        "Could not save your settings: " + e.getMessage());
            }
        };

        closeButton.setOnAction(e -> cancel.run());
        cancelButton.setOnAction(e -> cancel.run());
        saveButton.setOnAction(e -> save.run());

        StackPane frame = new StackPane(panel);
        frame.getStyleClass().add("settings-frame");
        if (translucent) {
            frame.setPadding(new Insets(24));
        }

        ViewLoader.applyAppStyles(panel);
        syncPanelTheme.run();

        Scene scene = translucent
                ? new Scene(frame, Color.TRANSPARENT)
                : new Scene(frame);
        scene.addEventHandler(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                e.consume();
                cancel.run();
            }
        });

        stage.setScene(scene);
        stage.setResizable(false);
        installSettingsResize(stage, frame);
        stage.setOnCloseRequest(e -> {
            e.consume();
            cancel.run();
        });
        stage.setOnHidden(e -> {
            if (settingsStage == stage) {
                settingsStage = null;
            }
        });

        // Place the panel where the user last left it, or centred over the
        // application on first use, then keep it inside the visible desktop.
        Rectangle2D area = settingsScreenBounds(owner);
        stage.sizeToScene();
        double width = stage.getWidth() > 1 ? stage.getWidth() : 592;
        double height = stage.getHeight() > 1
                ? stage.getHeight() : Math.min(760, area.getHeight() - 40);
        double savedX = PREFS.getDouble(PREF_SETTINGS_X, Double.NaN);
        double savedY = PREFS.getDouble(PREF_SETTINGS_Y, Double.NaN);
        // (0, 0) is never a deliberate placement and can be left behind by a
        // compositor that ignored the request, so treat it as "unset".
        boolean hasSaved = !Double.isNaN(savedX) && !Double.isNaN(savedY)
                && (savedX != 0 || savedY != 0);
        if (!FloatingWindow.usesCompositorMove()) {
            double x = hasSaved
                    ? savedX : area.getMinX() + (area.getWidth() - width) / 2.0;
            double y = hasSaved
                    ? savedY : area.getMinY() + (area.getHeight() - height) / 2.0;
            stage.setX(x);
            stage.setY(y);
        }

        // Drag the panel by its header. Buttons in the header keep their
        // normal click behaviour because drags skip targets inside a button.
        // Deltas are used instead of absolute offsets because a Wayland
        // compositor owns the window position and ignores Stage.setX/Y.
        double[] lastScreen = new double[2];
        final boolean[] dragging = {false};
        header.setOnMousePressed(e -> {
            if (e.getButton() != MouseButton.PRIMARY || isInsideButton(e.getTarget())
                    || isSettingsResizeActive(frame)) {
                dragging[0] = false;
                return;
            }
            dragging[0] = true;
            lastScreen[0] = e.getScreenX();
            lastScreen[1] = e.getScreenY();
            header.setCursor(Cursor.CLOSED_HAND);
        });
        header.setOnMouseDragged(e -> {
            if (!dragging[0] || !e.isPrimaryButtonDown() || isInsideButton(e.getTarget())) {
                return;
            }
            double dx = e.getScreenX() - lastScreen[0];
            double dy = e.getScreenY() - lastScreen[1];
            lastScreen[0] = e.getScreenX();
            lastScreen[1] = e.getScreenY();
            FloatingWindow.moveBy(stage, dx, dy);
            if (!FloatingWindow.usesCompositorMove()) {
                clampSettingsStage(stage);
            }
        });
        header.setOnMouseReleased(e -> {
            if (dragging[0]) {
                FloatingWindow.flush();
                if (!FloatingWindow.usesCompositorMove()) {
                    rememberSettingsStagePosition(stage);
                }
            }
            dragging[0] = false;
            header.setCursor(isSettingsResizeActive(frame) ? frame.getCursor() : Cursor.OPEN_HAND);
        });

        settingsStage = stage;
        stage.show();
        if (!FloatingWindow.usesCompositorMove()) {
            clampSettingsStage(stage);
        }

        // Always open at the top of the form: focus (or a late layout pass)
        // can otherwise leave the scroll pane part-way down the long form.
        Platform.runLater(() -> {
            scroll.setVvalue(0);
            scroll.requestFocus();
        });
    }

    /** Closes the floating appearance panel, if it is open. */
    private void closeSettingsPanel() {
        if (settingsStage != null) {
            Stage stage = settingsStage;
            settingsStage = null;
            stage.close();
        }
    }

    /** True when a mouse target sits inside a button, so header drags skip it. */
    private static boolean isInsideButton(Object target) {
        Node node = target instanceof Node ? (Node) target : null;
        while (node != null) {
            if (node instanceof Button) {
                return true;
            }
            node = node.getParent();
        }
        return false;
    }

    /** Visible bounds of the screen that currently holds the main window. */
    private static Rectangle2D settingsScreenBounds(Window window) {
        if (window != null) {
            List<Screen> screens = Screen.getScreensForRectangle(
                    window.getX(), window.getY(),
                    Math.max(1, window.getWidth()), Math.max(1, window.getHeight()));
            if (!screens.isEmpty()) {
                return screens.get(0).getVisualBounds();
            }
        }
        return Screen.getPrimary().getVisualBounds();
    }

    /** Keeps the floating panel wholly inside the visible desktop. */
    private static void clampSettingsStage(Stage stage) {
        if (stage == null || stage.getScene() == null) {
            return;
        }
        Rectangle2D area = settingsScreenBounds(stage);
        double margin = 6;
        double maxX = Math.max(area.getMinX() + margin,
                area.getMaxX() - stage.getWidth() - margin);
        double maxY = Math.max(area.getMinY() + margin,
                area.getMaxY() - stage.getHeight() - margin);
        stage.setX(Math.max(area.getMinX() + margin, Math.min(stage.getX(), maxX)));
        stage.setY(Math.max(area.getMinY() + margin, Math.min(stage.getY(), maxY)));
    }

    private static void rememberSettingsStagePosition(Stage stage) {
        if (stage == null) {
            return;
        }
        double x = stage.getX();
        double y = stage.getY();
        if (Double.isFinite(x) && Double.isFinite(y)) {
            PREFS.putDouble(PREF_SETTINGS_X, x);
            PREFS.putDouble(PREF_SETTINGS_Y, y);
        }
    }

    private static final String SETTINGS_RESIZE_KEY = "settingsResizeActive";

    private static boolean isSettingsResizeActive(Region frame) {
        return frame != null && Boolean.TRUE.equals(frame.getProperties().get(SETTINGS_RESIZE_KEY));
    }

    /**
     * Makes an undecorated floating panel resizable by dragging its edges or
     * corners. Uses stage size/position changes so it works on normal desktops;
     * on compositors that own placement, width/height still applies.
     */
    private static void installSettingsResize(Stage stage, Region frame) {
        final double margin = 8;
        final double minW = 420;
        final double minH = 320;
        final int[] mode = {0}; // bitmask: 1=left 2=right 4=top 8=bottom
        final double[] start = new double[6]; // screenX, screenY, x, y, w, h

        frame.setOnMouseMoved(e -> {
            int m = resizeMode(frame, e.getX(), e.getY(), margin);
            boolean was = isSettingsResizeActive(frame);
            frame.getProperties().put(SETTINGS_RESIZE_KEY, m != 0);
            if (m != 0 || was) {
                frame.setCursor(m == 0 ? Cursor.DEFAULT : cursorForResizeMode(m));
            }
        });
        frame.setOnMouseExited(e -> {
            if (mode[0] == 0) {
                frame.getProperties().put(SETTINGS_RESIZE_KEY, false);
                frame.setCursor(Cursor.DEFAULT);
            }
        });
        frame.setOnMousePressed(e -> {
            int m = resizeMode(frame, e.getX(), e.getY(), margin);
            if (e.getButton() != MouseButton.PRIMARY || m == 0) {
                mode[0] = 0;
                return;
            }
            mode[0] = m;
            start[0] = e.getScreenX();
            start[1] = e.getScreenY();
            start[2] = stage.getX();
            start[3] = stage.getY();
            start[4] = stage.getWidth();
            start[5] = stage.getHeight();
            frame.getProperties().put(SETTINGS_RESIZE_KEY, true);
            e.consume();
        });
        frame.setOnMouseDragged(e -> {
            int m = mode[0];
            if (m == 0 || !e.isPrimaryButtonDown()) {
                return;
            }
            double dx = e.getScreenX() - start[0];
            double dy = e.getScreenY() - start[1];
            double newX = start[2];
            double newY = start[3];
            double newW = start[4];
            double newH = start[5];

            if ((m & 2) != 0) { // right
                newW = Math.max(minW, start[4] + dx);
            }
            if ((m & 8) != 0) { // bottom
                newH = Math.max(minH, start[5] + dy);
            }
            if ((m & 1) != 0) { // left
                double w = Math.max(minW, start[4] - dx);
                if (!FloatingWindow.usesCompositorMove()) {
                    newX = start[2] + (start[4] - w);
                }
                newW = w;
            }
            if ((m & 4) != 0) { // top
                double h = Math.max(minH, start[5] - dy);
                if (!FloatingWindow.usesCompositorMove()) {
                    newY = start[3] + (start[5] - h);
                }
                newH = h;
            }

            if (!FloatingWindow.usesCompositorMove()) {
                stage.setX(newX);
                stage.setY(newY);
            }
            stage.setWidth(newW);
            stage.setHeight(newH);
            e.consume();
        });
        frame.setOnMouseReleased(e -> {
            if (mode[0] != 0) {
                mode[0] = 0;
                if (!FloatingWindow.usesCompositorMove()) {
                    rememberSettingsStagePosition(stage);
                }
            }
            int m = resizeMode(frame, e.getX(), e.getY(), margin);
            frame.getProperties().put(SETTINGS_RESIZE_KEY, m != 0);
            frame.setCursor(cursorForResizeMode(m));
        });
    }

    private static int resizeMode(Region frame, double x, double y, double margin) {
        double w = frame.getWidth();
        double h = frame.getHeight();
        if (w <= 0 || h <= 0) return 0;
        boolean left = x >= 0 && x <= margin;
        boolean right = x >= w - margin && x <= w;
        boolean top = y >= 0 && y <= margin;
        boolean bottom = y >= h - margin && y <= h;
        int m = 0;
        if (left) m |= 1;
        if (right) m |= 2;
        if (top) m |= 4;
        if (bottom) m |= 8;
        // Don't offer pure top-edge resize where the header drag lives; corners are fine.
        if (m == 4) return 0;
        // Under compositor-owned positioning, left/top resize would change size
        // without moving the origin (Stage.setX/Y is ignored), so disable it.
        if (FloatingWindow.usesCompositorMove()) {
            m &= ~(1 | 4); // drop left/top; keeps right/bottom/right-bottom
        }
        return m;
    }

    private static Cursor cursorForResizeMode(int m) {
        return switch (m) {
            case 1, 2 -> Cursor.H_RESIZE;       // left/right
            case 8 -> Cursor.V_RESIZE;           // bottom
            case 5 -> Cursor.NW_RESIZE;          // left+top
            case 6 -> Cursor.NE_RESIZE;          // right+top
            case 9 -> Cursor.SW_RESIZE;          // left+bottom
            case 10 -> Cursor.SE_RESIZE;         // right+bottom
            default -> Cursor.DEFAULT;
        };
    }

    /**
     * Wraps a long settings form in a lightweight scroll area. The viewport
     * height is capped to the screen so the panel never grows past the
     * taskbar, and the wheel/drag keeps the lower sections reachable.
     */
    private static ScrollPane scrollWrap(Node content, double width, double height) {
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setPannable(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.getStyleClass().add("settings-scroll");
        scroll.setPrefViewportWidth(width);
        scroll.setPrefViewportHeight(height);
        scroll.setMinHeight(180);
        scroll.setMaxHeight(Double.MAX_VALUE);
        return scroll;
    }

    /** Leaves room for the panel header, footer and window chrome. */
    private static double settingsViewportHeight() {
        try {
            return Math.max(320, Math.min(560,
                    Screen.getPrimary().getVisualBounds().getHeight() - 210));
        } catch (Exception ignored) {
            return 500;
        }
    }

    // ------------------------------------------------------------------
    // Two-factor authentication (TOTP + recovery codes)
    // ------------------------------------------------------------------

    private Node buildTwoFactorSection(Window owner, User user) {
        Label title = new Label("Two-factor authentication (2FA)");
        title.getStyleClass().add("card-title");

        boolean enabled = user.twoFactorEnabled();
        Label status = new Label(enabled
                ? "Enabled. A 6-digit authenticator code is required at sign-in."
                : "Off. Turn on 2FA to protect this account with an authenticator app code.");
        status.getStyleClass().add("form-hint");
        status.setWrapText(true);

        Button enableBtn = new Button(enabled ? "Regenerate recovery codes" : "Enable 2FA");
        enableBtn.getStyleClass().add(enabled ? "btn-ghost" : "btn-primary");
        Button disableBtn = new Button("Disable 2FA");
        disableBtn.getStyleClass().add("btn-danger-ghost");
        disableBtn.setVisible(enabled);
        disableBtn.setManaged(enabled);

        Label feedback = new Label();
        feedback.getStyleClass().add("form-hint");
        feedback.setWrapText(true);
        feedback.setVisible(false);
        feedback.setManaged(false);

        enableBtn.setOnAction(e -> {
            if (user.twoFactorEnabled()) {
                regenerateRecoveryCodes(owner, user, feedback, status);
            } else {
                showEnableTwoFactorDialog(owner, user, feedback, status, enableBtn, disableBtn);
            }
        });
        disableBtn.setOnAction(e -> disableTwoFactor(owner, user, feedback, status, enableBtn, disableBtn));

        HBox actions = new HBox(10, enableBtn, disableBtn);
        actions.setAlignment(Pos.CENTER_LEFT);

        VBox box = new VBox(8, title, status, actions, feedback);
        box.getStyleClass().add("card");
        return box;
    }

    private static String currentTotp(String secret) throws Exception {
        String normalized = secret == null ? "" : secret.replace(" ", "").replace("-", "").toUpperCase();
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        int buffer = 0, bitsLeft = 0;
        for (char c : normalized.toCharArray()) {
            int val;
            if (c >= 'A' && c <= 'Z') val = c - 'A';
            else if (c >= '2' && c <= '7') val = c - '2' + 26;
            else continue;
            buffer = (buffer << 5) | val;
            bitsLeft += 5;
            if (bitsLeft >= 8) { bitsLeft -= 8; out.write((buffer >> bitsLeft) & 0xff); }
        }
        byte[] key = out.toByteArray();
        long counter = System.currentTimeMillis() / 1000L / 30L;
        byte[] msg = java.nio.ByteBuffer.allocate(8).putLong(counter).array();
        javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA1");
        mac.init(new javax.crypto.spec.SecretKeySpec(key, "HmacSHA1"));
        byte[] hash = mac.doFinal(msg);
        int off = hash[hash.length - 1] & 0x0f;
        int binary = ((hash[off] & 0x7f) << 24) | ((hash[off + 1] & 0xff) << 16) | ((hash[off + 2] & 0xff) << 8) | (hash[off + 3] & 0xff);
        int otp = binary % 1_000_000;
        return String.format("%06d", otp);
    }

    private void showEnableTwoFactorDialog(Window owner, User user, Label feedback, Label status,
                                           Button enableBtn, Button disableBtn) {
        String secret = com.deihs.mms.util.TwoFactorAuth.generateSecret();
        String uri = com.deihs.mms.util.TwoFactorAuth.otpAuthUri("DEIHS MMS", user.username(), secret);
        List<String> recoveryCodes = com.deihs.mms.util.TwoFactorAuth.generateRecoveryCodes();

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.initModality(Modality.WINDOW_MODAL);
        dialog.setTitle("Enable Two-Factor Authentication");
        dialog.setHeaderText("Scan or enter this secret in your authenticator app");

        Label intro = new Label("1) Add this account in Google Authenticator / Microsoft Authenticator / Aegis.\n"
                + "2) Enter the 6-digit code to confirm.\n"
                + "3) Save the recovery codes in a safe place (shown once).");
        intro.setWrapText(true);

        javafx.scene.control.TextField secretField = new javafx.scene.control.TextField(secret);
        secretField.setEditable(false);
        javafx.scene.control.TextField uriField = new javafx.scene.control.TextField(uri);
        uriField.setEditable(false);
        javafx.scene.control.TextField codeField = new javafx.scene.control.TextField();
        codeField.setPromptText("123456");

        Label liveCode = new Label();
        liveCode.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #0f6a3f;");
        Label liveHint = new Label("Live code for this secret (refreshes every 30s). Use this if testing on this PC.");
        liveHint.getStyleClass().add("form-hint");
        liveHint.setWrapText(true);
        javafx.animation.Timeline totpTimer = new javafx.animation.Timeline(
                new javafx.animation.KeyFrame(javafx.util.Duration.ZERO, e -> {
                    try {
                        long now = System.currentTimeMillis() / 1000L;
                        long step = 30L;
                        long remaining = step - (now % step);
                        // compute code via reflection-free helper by verifying? no helper exposed; compute locally
                        liveCode.setText(currentTotp(secret) + "  (" + remaining + "s)");
                    } catch (Exception ex) { liveCode.setText("(unavailable)"); }
                }),
                new javafx.animation.KeyFrame(javafx.util.Duration.seconds(1))
        );
        totpTimer.setCycleCount(javafx.animation.Animation.INDEFINITE);
        totpTimer.play();

        StringBuilder codesText = new StringBuilder();
        for (String c : recoveryCodes) {
            if (codesText.length() > 0) codesText.append('\n');
            codesText.append(com.deihs.mms.util.TwoFactorAuth.prettyRecoveryCode(c));
        }
        javafx.scene.control.TextArea codesArea = new javafx.scene.control.TextArea(codesText.toString());
        codesArea.setEditable(false);
        codesArea.setPrefRowCount(6);
        codesArea.setWrapText(true);

        Label msg = new Label();
        msg.setWrapText(true);
        msg.setStyle("-fx-text-fill: #8B1E1E;");

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.setPadding(new Insets(10, 0, 0, 0));
        int r = 0;
        grid.add(intro, 0, r++, 2, 1);
        grid.add(new Label("Secret key"), 0, r); grid.add(secretField, 1, r++);
        grid.add(new Label("otpauth URI"), 0, r); grid.add(uriField, 1, r++);
        VBox liveBox = new VBox(2, liveCode, liveHint);
        grid.add(new Label("Live code (PC)"), 0, r); grid.add(liveBox, 1, r++);
        grid.add(new Label("Authenticator code"), 0, r); grid.add(codeField, 1, r++);
        grid.add(new Label("Recovery codes (save now)"), 0, r); grid.add(codesArea, 1, r++);
        grid.add(msg, 0, r, 2, 1);
        ColumnConstraints a = new ColumnConstraints(); a.setMinWidth(150);
        ColumnConstraints b = new ColumnConstraints(); b.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(a, b);
        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().setPrefWidth(640);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);
        Button ok = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        ok.setText("Enable 2FA");
        ViewLoader.applyAppStyles(dialog.getDialogPane());
        dialog.setOnHidden(e -> totpTimer.stop());

        ok.addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            String code = codeField.getText() == null ? "" : codeField.getText().trim();
            if (!com.deihs.mms.util.TwoFactorAuth.verifyTotp(secret, code)) {
                msg.setText("Invalid code. Check the secret in your authenticator app and try again.");
                ev.consume();
                return;
            }
            try {
                String hashes = com.deihs.mms.util.TwoFactorAuth.hashRecoveryCodes(recoveryCodes);
                new com.deihs.mms.dao.UserDao().enableTwoFactor(user.id(), secret, hashes);
                new com.deihs.mms.dao.AuditDao().log(user.id(), "2FA_ENABLED", "USER",
                        String.valueOf(user.id()), "Enabled TOTP two-factor authentication");
                // Update in-memory session copy.
                User refreshed = new com.deihs.mms.dao.UserDao().findById(user.id()).orElse(user);
                com.deihs.mms.service.Session.set(refreshed);
            } catch (SQLException ex) {
                msg.setText("Could not enable 2FA: " + ex.getMessage());
                ev.consume();
            }
        });

        dialog.showAndWait().ifPresent(bt -> {
            if (bt == ButtonType.OK) {
                status.setText("Enabled. A 6-digit authenticator code is required at sign-in.");
                enableBtn.setText("Regenerate recovery codes");
                enableBtn.getStyleClass().remove("btn-primary");
                if (!enableBtn.getStyleClass().contains("btn-ghost")) enableBtn.getStyleClass().add("btn-ghost");
                disableBtn.setVisible(true);
                disableBtn.setManaged(true);
                feedback.setText("2FA enabled. Recovery codes were shown once — keep them safe.");
                feedback.setVisible(true);
                feedback.setManaged(true);
            }
        });
    }

    private void regenerateRecoveryCodes(Window owner, User user, Label feedback, Label status) {
        User current = com.deihs.mms.service.Session.get();
        if (current == null) return;
        List<String> codes = com.deihs.mms.util.TwoFactorAuth.generateRecoveryCodes();
        try {
            String hashes = com.deihs.mms.util.TwoFactorAuth.hashRecoveryCodes(codes);
            new com.deihs.mms.dao.UserDao().updateTwoFactorRecovery(current.id(), hashes);
            new com.deihs.mms.dao.AuditDao().log(current.id(), "2FA_RECOVERY_REGENERATED", "USER",
                    String.valueOf(current.id()), "Regenerated 2FA recovery codes");
            showRecoveryCodesDialog(owner, codes);
            feedback.setText("Recovery codes regenerated. Old recovery codes no longer work.");
            feedback.setVisible(true);
            feedback.setManaged(true);
        } catch (SQLException ex) {
            com.deihs.mms.util.AlertUtil.error(owner, "2FA", "Could not regenerate recovery codes: " + ex.getMessage());
        }
    }

    private void disableTwoFactor(Window owner, User user, Label feedback, Label status,
                                  Button enableBtn, Button disableBtn) {
        User current = com.deihs.mms.service.Session.get();
        if (current == null) return;
        if (!com.deihs.mms.util.AlertUtil.confirm(owner, "Disable 2FA",
                "Disable two-factor authentication for this account?\n\nYou will only need your password to sign in. You can enable 2FA again later.")) {
            return;
        }
        try {
            new com.deihs.mms.dao.UserDao().disableTwoFactor(current.id());
            new com.deihs.mms.dao.AuditDao().log(current.id(), "2FA_DISABLED", "USER",
                    String.valueOf(current.id()), "Disabled two-factor authentication");
            User refreshed = new com.deihs.mms.dao.UserDao().findById(current.id()).orElse(current);
            com.deihs.mms.service.Session.set(refreshed);
            status.setText("Off. Turn on 2FA to protect this account with an authenticator app code.");
            enableBtn.setText("Enable 2FA");
            enableBtn.getStyleClass().remove("btn-ghost");
            if (!enableBtn.getStyleClass().contains("btn-primary")) enableBtn.getStyleClass().add("btn-primary");
            disableBtn.setVisible(false);
            disableBtn.setManaged(false);
            feedback.setText("2FA disabled.");
            feedback.setVisible(true);
            feedback.setManaged(true);
        } catch (SQLException ex) {
            com.deihs.mms.util.AlertUtil.error(owner, "2FA", "Could not disable 2FA: " + ex.getMessage());
        }
    }

    private void showRecoveryCodesDialog(Window owner, List<String> codes) {
        StringBuilder text = new StringBuilder();
        for (String c : codes) {
            if (text.length() > 0) text.append('\n');
            text.append(com.deihs.mms.util.TwoFactorAuth.prettyRecoveryCode(c));
        }
        javafx.scene.control.TextArea area = new javafx.scene.control.TextArea(text.toString());
        area.setEditable(false);
        area.setPrefRowCount(8);
        area.setWrapText(true);
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.initModality(Modality.WINDOW_MODAL);
        dialog.setTitle("Recovery Codes");
        dialog.setHeaderText("Save these recovery codes now");
        Label hint = new Label("Each code can be used once if you lose access to your authenticator app.");
        hint.setWrapText(true);
        VBox content = new VBox(10, hint, area);
        content.setPadding(new Insets(10, 0, 0, 0));
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        ViewLoader.applyAppStyles(dialog.getDialogPane());
        dialog.showAndWait();
    }

    // ------------------------------------------------------------------
    // LAN web portal / login QR
    // ------------------------------------------------------------------

    private Node buildLanWebSection(Window owner) {
        Label title = new Label("LAN Login QR / Web Portal");
        title.getStyleClass().add("card-title");

        Label hint = new Label("Start the embedded LAN web page so phones on the same school network can scan a QR code and open the DEIHS MMS login portal.");
        hint.getStyleClass().add("form-hint");
        hint.setWrapText(true);
        hint.setMaxWidth(340);

        com.deihs.mms.service.LanWebServerService svc = com.deihs.mms.service.LanWebServerService.get();
        Label urlLabel = new Label(svc.isRunning() ? lanUrlText(svc.getLanUrl()) : "Portal stopped. Default port: " + com.deihs.mms.service.LanWebServerService.getConfiguredPort());
        urlLabel.getStyleClass().add("form-hint");
        urlLabel.setWrapText(true);
        urlLabel.setMaxWidth(340);

        javafx.scene.image.ImageView qrView = new javafx.scene.image.ImageView();
        qrView.setFitWidth(180);
        qrView.setFitHeight(180);
        qrView.setPreserveRatio(true);
        qrView.setVisible(svc.isRunning());
        qrView.setManaged(svc.isRunning());
        if (svc.isRunning()) {
            try { qrView.setImage(com.deihs.mms.util.QrCode.toFxImage(svc.getLanUrl(), 8, 4)); } catch (Exception ignored) {}
        }

        Button startStop = new Button(svc.isRunning() ? "Stop portal" : "Start portal");
        startStop.getStyleClass().add("btn-ghost");
        Button copy = new Button("Copy URL");
        copy.getStyleClass().add("btn-ghost");
        copy.setDisable(!svc.isRunning());

        Runnable refresh = () -> {
            boolean running = svc.isRunning();
            startStop.setText(running ? "Stop portal" : "Start portal");
            urlLabel.setText(running ? lanUrlText(svc.getLanUrl()) : "Portal stopped. Default port: " + com.deihs.mms.service.LanWebServerService.getConfiguredPort());
            qrView.setVisible(running);
            qrView.setManaged(running);
            copy.setDisable(!running);
            if (running) {
                try { qrView.setImage(com.deihs.mms.util.QrCode.toFxImage(svc.getLanUrl(), 8, 4)); } catch (Exception ignored) {}
            }
        };

        startStop.setOnAction(e -> {
            try {
                if (svc.isRunning()) {
                    svc.stop();
                    com.deihs.mms.service.LanWebServerService.setConfiguredEnabled(false);
                } else {
                    svc.start();
                    com.deihs.mms.service.LanWebServerService.setConfiguredEnabled(true);
                }
                refresh.run();
            } catch (Exception ex) {
                AlertUtil.error(owner, "LAN web portal", ex.getMessage(), ex);
            }
        });
        copy.setOnAction(e -> {
            javafx.scene.input.Clipboard cb = javafx.scene.input.Clipboard.getSystemClipboard();
            javafx.scene.input.ClipboardContent cc = new javafx.scene.input.ClipboardContent();
            cc.putString(svc.getLanUrl());
            cb.setContent(cc);
            AlertUtil.info(owner, "Copied", "LAN portal URL copied to clipboard.");
        });

        HBox buttons = new HBox(8, startStop, copy);
        VBox box = new VBox(6, title, hint, buttons, urlLabel, qrView);
        box.getStyleClass().add("settings-section");
        return box;
    }

    private String lanUrlText(String url) {
        if (url == null) return "";
        if (url.contains("127.0.0.1") || url.contains("localhost")) {
            return url + "\n\nThis PC has no LAN IP detected (using localhost). Phones cannot open this QR. Connect to the school LAN/Wi-Fi, then stop/start the portal.";
        }
        return url + "\n\nScan this from a phone on the same school network.";
    }

    private Node buildDigestSection(Window owner) {
        Label title = new Label("Scheduled email digest");
        title.getStyleClass().add("card-title");
        Label hint = new Label("Send a daily maintenance summary email (open, overdue, SLA breached, recent requests) to selected roles. Requires SMTP settings in db.properties.");
        hint.getStyleClass().add("form-hint");
        hint.setWrapText(true);
        hint.setMaxWidth(340);

        com.deihs.mms.service.DigestService svc = new com.deihs.mms.service.DigestService();
        javafx.scene.control.CheckBox enabled = new javafx.scene.control.CheckBox("Enable daily digest");
        enabled.setSelected(svc.isEnabled());
        javafx.scene.control.Spinner<Integer> hour = new javafx.scene.control.Spinner<>(0, 23, svc.getHour());
        hour.setEditable(true); hour.setPrefWidth(90);
        javafx.scene.control.Spinner<Integer> minute = new javafx.scene.control.Spinner<>(0, 59, svc.getMinute());
        minute.setEditable(true); minute.setPrefWidth(90);
        javafx.scene.control.CheckBox adminRole = new javafx.scene.control.CheckBox("Admins");
        javafx.scene.control.CheckBox headRole = new javafx.scene.control.CheckBox("Maintenance Heads");
        String roles = svc.getRoles() == null ? "" : svc.getRoles().toUpperCase();
        adminRole.setSelected(roles.contains("ADMIN"));
        headRole.setSelected(roles.contains("MAINT_HEAD"));
        Label lastSent = new Label("Last sent: " + (svc.getLastSent().isBlank() ? "never" : svc.getLastSent()));
        lastSent.getStyleClass().add("form-hint");
        lastSent.setWrapText(true); lastSent.setMaxWidth(340);
        Label status = new Label("");
        status.getStyleClass().add("form-hint"); status.setWrapText(true); status.setMaxWidth(340);

        Button save = new Button("Save digest settings");
        save.getStyleClass().add("btn-ghost");
        Button sendNow = new Button("Send digest now");
        sendNow.getStyleClass().add("btn-ghost");

        save.setOnAction(e -> {
            try {
                java.util.List<String> selectedRoles = new java.util.ArrayList<>();
                if (adminRole.isSelected()) selectedRoles.add("ADMIN");
                if (headRole.isSelected()) selectedRoles.add("MAINT_HEAD");
                if (selectedRoles.isEmpty()) throw new IllegalArgumentException("Select at least one recipient role.");
                svc.setEnabled(enabled.isSelected(), Session.get().id());
                svc.setTime(hour.getValue(), minute.getValue(), Session.get().id());
                svc.setRoles(String.join(",", selectedRoles), Session.get().id());
                status.setText("Digest settings saved.");
            } catch (Exception ex) {
                AlertUtil.error(owner, "Digest settings", ex.getMessage(), ex);
            }
        });

        sendNow.setOnAction(e -> {
            sendNow.setDisable(true);
            status.setText("Sending digest...");
            javafx.concurrent.Task<Integer> task = new javafx.concurrent.Task<>() {
                @Override protected Integer call() throws Exception { return svc.sendDigestNow(Session.get().id()); }
            };
            task.setOnSucceeded(ev -> {
                sendNow.setDisable(false);
                status.setText("Digest sent to " + task.getValue() + " recipient(s).");
                lastSent.setText("Last sent: " + svc.getLastSent());
            });
            task.setOnFailed(ev -> {
                sendNow.setDisable(false);
                Throwable ex = task.getException();
                status.setText("Digest send failed.");
                AlertUtil.error(owner, "Digest", ex == null ? "Unknown error" : ex.getMessage(), ex);
            });
            Thread t = new Thread(task, "digest-send-now");
            t.setDaemon(true);
            t.start();
        });

        javafx.scene.layout.GridPane grid = new javafx.scene.layout.GridPane();
        grid.setHgap(8); grid.setVgap(8);
        grid.add(new Label("Hour"), 0, 0); grid.add(hour, 1, 0);
        grid.add(new Label("Minute"), 0, 1); grid.add(minute, 1, 1);
        VBox rolesBox = new VBox(4, adminRole, headRole);
        grid.add(new Label("Recipients"), 0, 2); grid.add(rolesBox, 1, 2);

        VBox box = new VBox(6, title, hint, enabled, grid, new HBox(8, save, sendNow), lastSent, status);
        box.getStyleClass().add("settings-section");
        return box;
    }

    // ------------------------------------------------------------------
    // SLA / escalation rules (administrators)
    // ------------------------------------------------------------------

    private Node buildSlaSection(Window owner) {
        Label title = new Label("SLA / escalation rules");
        title.getStyleClass().add("card-title");
        Label hint = new Label("Set target resolution hours by priority. Breached active requests are escalated automatically and admins/maintenance heads are notified.");
        hint.getStyleClass().add("form-hint");
        hint.setWrapText(true);
        hint.setMaxWidth(340);

        javafx.scene.layout.GridPane grid = new javafx.scene.layout.GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.add(new Label("Priority"), 0, 0);
        grid.add(new Label("Target hours"), 1, 0);
        grid.add(new Label("Active"), 2, 0);

        java.util.List<com.deihs.mms.model.SlaPolicy> policies = new java.util.ArrayList<>();
        try {
            policies = new com.deihs.mms.dao.SlaPolicyDao().findAll();
        } catch (Exception e) {
            grid.add(new Label("Could not load SLA policies: " + e.getMessage()), 0, 1, 3, 1);
        }

        java.util.List<javafx.scene.control.TextField> hourFields = new java.util.ArrayList<>();
        java.util.List<javafx.scene.control.CheckBox> activeBoxes = new java.util.ArrayList<>();
        int row = 1;
        for (com.deihs.mms.model.SlaPolicy p : policies) {
            Label pr = new Label(p.priority());
            pr.setStyle("-fx-font-weight:bold;");
            javafx.scene.control.TextField hrs = new javafx.scene.control.TextField(String.valueOf(p.targetHours()));
            hrs.setPrefWidth(90);
            javafx.scene.control.CheckBox active = new javafx.scene.control.CheckBox();
            active.setSelected(p.active());
            grid.add(pr, 0, row);
            grid.add(hrs, 1, row);
            grid.add(active, 2, row);
            hourFields.add(hrs);
            activeBoxes.add(active);
            row++;
        }

        Button save = new Button("Save SLA rules");
        save.getStyleClass().add("btn-ghost");
        Button checkNow = new Button("Run SLA check now");
        checkNow.getStyleClass().add("btn-ghost");
        Label status = new Label("");
        status.getStyleClass().add("form-hint");
        status.setWrapText(true);
        status.setMaxWidth(340);

        final java.util.List<com.deihs.mms.model.SlaPolicy> loaded = policies;
        save.setOnAction(e -> {
            try {
                com.deihs.mms.dao.SlaPolicyDao dao = new com.deihs.mms.dao.SlaPolicyDao();
                for (int i = 0; i < loaded.size(); i++) {
                    com.deihs.mms.model.SlaPolicy p = loaded.get(i);
                    int hrs;
                    try { hrs = Integer.parseInt(hourFields.get(i).getText().trim()); }
                    catch (Exception ex) { throw new IllegalArgumentException("Target hours for " + p.priority() + " must be a number."); }
                    if (hrs < 1 || hrs > 8760) throw new IllegalArgumentException("Target hours for " + p.priority() + " must be between 1 and 8760.");
                    dao.update(p.id(), hrs, activeBoxes.get(i).isSelected());
                }
                status.setText("SLA rules saved.");
                AlertUtil.info(owner, "SLA rules", "SLA rules saved.");
            } catch (Exception ex) {
                AlertUtil.error(owner, "SLA rules", ex.getMessage(), ex);
            }
        });

        checkNow.setOnAction(e -> {
            checkNow.setDisable(true);
            status.setText("Checking SLA breaches...");
            Task<java.util.List<com.deihs.mms.service.SlaService.Escalation>> task = new Task<>() {
                @Override protected java.util.List<com.deihs.mms.service.SlaService.Escalation> call() throws Exception {
                    return new com.deihs.mms.service.SlaService().checkAndEscalate();
                }
            };
            task.setOnSucceeded(ev -> {
                checkNow.setDisable(false);
                int n = task.getValue().size();
                status.setText(n == 0 ? "SLA check complete. No new escalations." : "SLA check complete. Escalated " + n + " request(s).");
                refreshNotifications();
            });
            task.setOnFailed(ev -> {
                checkNow.setDisable(false);
                Throwable ex = task.getException();
                status.setText("SLA check failed.");
                AlertUtil.error(owner, "SLA check", ex == null ? "Unknown error" : ex.getMessage(), ex);
            });
            Thread t = new Thread(task, "sla-check-now");
            t.setDaemon(true);
            t.start();
        });

        HBox buttons = new HBox(8, save, checkNow);
        VBox box = new VBox(6, title, hint, grid, buttons, status);
        box.getStyleClass().add("settings-section");
        return box;
    }

    private Node buildHighCostApprovalSection(Window owner) {
        Label title = new Label("High-cost repair approval");
        title.getStyleClass().add("card-title");
        Label hint = new Label("Repairs at or above this PHP amount require Admin/Maintenance Head approval before completion. Set 0 to disable.");
        hint.getStyleClass().add("form-hint");
        hint.setWrapText(true); hint.setMaxWidth(340);
        javafx.scene.control.TextField thresholdField = new javafx.scene.control.TextField();
        thresholdField.setPrefWidth(120);
        int current = 0;
        try { current = new com.deihs.mms.service.RequestDetailService().highCostThreshold(); } catch (Exception ignored) {}
        thresholdField.setText(String.valueOf(current));
        Button save = new Button("Save threshold");
        save.getStyleClass().add("btn-ghost");
        Label status = new Label("");
        status.getStyleClass().add("form-hint"); status.setWrapText(true); status.setMaxWidth(340);
        save.setOnAction(e -> {
            try {
                int val = Integer.parseInt(thresholdField.getText().trim());
                new com.deihs.mms.service.RequestDetailService().setHighCostThreshold(val, Session.get());
                status.setText("Threshold saved: " + val + " PHP" + (val <= 0 ? " (disabled)." : "."));
            } catch (Exception ex) {
                status.setText("");
                AlertUtil.error(owner, "High-cost threshold", ex.getMessage(), ex);
            }
        });
        javafx.scene.layout.GridPane grid = new javafx.scene.layout.GridPane();
        grid.setHgap(8); grid.setVgap(8);
        grid.add(new Label("Threshold (PHP)"), 0, 0);
        grid.add(thresholdField, 1, 0);
        VBox box = new VBox(6, title, hint, grid, new HBox(8, save), status);
        box.getStyleClass().add("settings-section");
        return box;
    }

    private Node buildChecklistTemplatesSection(Window owner) {
        Label title = new Label("Checklist templates");
        title.getStyleClass().add("card-title");
        Label hint = new Label("Create reusable maintenance checklists that can be applied to requests.");
        hint.getStyleClass().add("form-hint");
        hint.setWrapText(true); hint.setMaxWidth(340);
        Button open = new Button("Manage templates");
        open.getStyleClass().add("btn-ghost");
        open.setOnAction(e -> openChecklistTemplatesDialog(owner));
        VBox box = new VBox(6, title, hint, open);
        box.getStyleClass().add("settings-section");
        return box;
    }

    private void openChecklistTemplatesDialog(Window owner) {
        com.deihs.mms.service.ChecklistService svc = new com.deihs.mms.service.ChecklistService();
        Dialog<Void> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Checklist Templates");
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.getDialogPane().getStyleClass().add("form-dialog");

        javafx.scene.control.TableView<com.deihs.mms.model.ChecklistTemplate> table = new javafx.scene.control.TableView<>();
        table.setColumnResizePolicy(javafx.scene.control.TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        javafx.scene.control.TableColumn<com.deihs.mms.model.ChecklistTemplate, String> nameCol = new javafx.scene.control.TableColumn<>("NAME");
        nameCol.setCellValueFactory(c -> new javafx.beans.property.ReadOnlyStringWrapper(c.getValue().name()));
        javafx.scene.control.TableColumn<com.deihs.mms.model.ChecklistTemplate, String> catCol = new javafx.scene.control.TableColumn<>("CATEGORY");
        catCol.setCellValueFactory(c -> new javafx.beans.property.ReadOnlyStringWrapper(c.getValue().category() == null ? "" : c.getValue().category()));
        javafx.scene.control.TableColumn<com.deihs.mms.model.ChecklistTemplate, String> itemsCol = new javafx.scene.control.TableColumn<>("ITEMS");
        itemsCol.setCellValueFactory(c -> new javafx.beans.property.ReadOnlyStringWrapper(String.valueOf(c.getValue().items().size())));
        javafx.scene.control.TableColumn<com.deihs.mms.model.ChecklistTemplate, String> activeCol = new javafx.scene.control.TableColumn<>("ACTIVE");
        activeCol.setCellValueFactory(c -> new javafx.beans.property.ReadOnlyStringWrapper(c.getValue().active() ? "Yes" : "No"));
        table.getColumns().addAll(nameCol, catCol, itemsCol, activeCol);
        table.setPlaceholder(new Label("No checklist templates yet."));

        javafx.scene.control.TextField nameField = new javafx.scene.control.TextField(); nameField.setPromptText("Template name");
        javafx.scene.control.TextField catField = new javafx.scene.control.TextField(); catField.setPromptText("Category (optional)");
        javafx.scene.control.TextField descField = new javafx.scene.control.TextField(); descField.setPromptText("Description (optional)");
        javafx.scene.control.TextArea itemsArea = new javafx.scene.control.TextArea(); itemsArea.setPromptText("One checklist item per line"); itemsArea.setPrefRowCount(6);
        javafx.scene.control.CheckBox activeBox = new javafx.scene.control.CheckBox("Active"); activeBox.setSelected(true);
        Label err = new Label(); err.getStyleClass().add("form-error"); err.setVisible(false); err.setManaged(false);
        Button newBtn = new Button("New"); newBtn.getStyleClass().add("btn-ghost");
        Button saveBtn = new Button("Save Template"); saveBtn.getStyleClass().add("btn-primary");
        final int[] editingId = {-1};

        Runnable reload = () -> {
            try { table.setItems(javafx.collections.FXCollections.observableArrayList(svc.templates(true))); }
            catch (Exception ex) { err.setText(ex.getMessage()); err.setVisible(true); err.setManaged(true); }
        };
        newBtn.setOnAction(e -> { editingId[0] = -1; nameField.clear(); catField.clear(); descField.clear(); itemsArea.clear(); activeBox.setSelected(true); });
        table.getSelectionModel().selectedItemProperty().addListener((obs, o, n) -> {
            if (n == null) return;
            editingId[0] = n.id(); nameField.setText(n.name()); catField.setText(n.category()==null?"":n.category()); descField.setText(n.description()==null?"":n.description()); activeBox.setSelected(n.active());
            itemsArea.setText(String.join("\n", n.items()));
        });
        saveBtn.setOnAction(e -> {
            err.setVisible(false); err.setManaged(false);
            try {
                java.util.List<String> items = new java.util.ArrayList<>();
                for (String line : itemsArea.getText().split("\\R")) if (!line.trim().isEmpty()) items.add(line.trim());
                Integer id = editingId[0] <= 0 ? null : editingId[0];
                svc.saveTemplate(id, nameField.getText(), catField.getText(), descField.getText(), activeBox.isSelected(), items, Session.get());
                reload.run();
                newBtn.fire();
            } catch (Exception ex) { err.setText(ex.getMessage()); err.setVisible(true); err.setManaged(true); }
        });

        VBox form = new VBox(8, new Label("Template details"), nameField, catField, descField, itemsArea, activeBox, err, new HBox(8, newBtn, saveBtn));
        form.setPrefWidth(360);
        HBox body = new HBox(12, table, form);
        HBox.setHgrow(table, javafx.scene.layout.Priority.ALWAYS);
        body.setPrefSize(980, 560);
        dialog.getDialogPane().setContent(body);
        ViewLoader.applyAppStyles(dialog.getDialogPane());
        reload.run();
        dialog.showAndWait();
    }

    // ------------------------------------------------------------------
    // Backup & restore (administrators)
    // ------------------------------------------------------------------

    private Node buildBackupSection(Window owner) {
        Label title = new Label("Backup & restore");
        title.getStyleClass().add("card-title");

        Label hint = new Label("Save a complete copy of the database, or restore a "
                + "previous backup. Restoring replaces all current records.");
        hint.getStyleClass().add("form-hint");
        hint.setWrapText(true);
        hint.setMaxWidth(340);

        Label health = new Label(BackupService.backupHealthMessage(7));
        health.getStyleClass().add("form-hint");
        health.setWrapText(true);
        health.setMaxWidth(340);
        health.setStyle(BackupService.isBackupStale(7)
                ? "-fx-text-fill:#b45309; -fx-font-weight:bold;"
                : "-fx-text-fill:#166534;");

        Label status = new Label(lastBackupText());
        status.getStyleClass().add("form-hint");
        status.setWrapText(true);
        status.setMaxWidth(340);

        ProgressBar progress = new ProgressBar();
        progress.setMaxWidth(Double.MAX_VALUE);
        progress.setVisible(false);
        progress.setManaged(false);

        Button backup = new Button("Back up now…");
        backup.getStyleClass().add("btn-ghost");
        Button restore = new Button("Restore from file…");
        restore.getStyleClass().add("btn-ghost");
        Button verify = new Button("Verify backup");
        verify.getStyleClass().add("btn-ghost");

        Runnable refreshHealth = () -> {
            health.setText(BackupService.backupHealthMessage(7));
            health.setStyle(BackupService.isBackupStale(7)
                    ? "-fx-text-fill:#b45309; -fx-font-weight:bold;"
                    : "-fx-text-fill:#166534;");
            status.setText(lastBackupText());
        };

        backup.setOnAction(e -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Save database backup");
            chooser.setInitialDirectory(BackupService.defaultFolder().toFile());
            chooser.setInitialFileName(BackupService.suggestedFileName());
            chooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("SQL dump", "*.sql"));
            File chosen = chooser.showSaveDialog(owner);
            if (chosen == null) {
                return;
            }
            Path target = chosen.toPath();
            if (!target.getFileName().toString().toLowerCase().endsWith(".sql")) {
                target = target.resolveSibling(target.getFileName() + ".sql");
            }
            runBackup(target, status, progress, backup, restore, owner, refreshHealth);
        });

        restore.setOnAction(e -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Choose a backup to restore");
            chooser.setInitialDirectory(BackupService.defaultFolder().toFile());
            chooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("SQL dump", "*.sql"));
            File chosen = chooser.showOpenDialog(owner);
            if (chosen == null) {
                return;
            }
            boolean ok = AlertUtil.confirm(owner, "Restore database",
                    "This will replace ALL current records with the contents of\n"
                            + chosen.getName() + ".\n\nContinue?");
            if (!ok) {
                return;
            }
            runRestore(chosen.toPath(), status, progress, backup, restore, owner, refreshHealth);
        });

        verify.setOnAction(e -> {
            String result = BackupService.verifyLastBackup();
            AlertUtil.info(owner, "Backup verification", result);
            refreshHealth.run();
        });

        HBox buttons = new HBox(8, backup, restore, verify);
        buttons.setFillHeight(true);

        VBox box = new VBox(6, title, hint, health, buttons, status, progress);
        box.getStyleClass().add("settings-section");
        return box;
    }

    private static String lastBackupText() {
        String last = BackupService.lastBackupAt();
        if (last == null || last.isBlank()) {
            return "No backup has been taken from this PC yet.";
        }
        int split = last.indexOf('|');
        String stamp = split < 0 ? last : last.substring(0, split);
        String path = split < 0 ? "" : last.substring(split + 1);
        return "Last backup: " + stamp + (path.isBlank() ? "" : "  ·  " + path);
    }

    private void runBackup(Path target, Label status, ProgressBar progress,
                           Button backup, Button restore, Window owner, Runnable after) {
        setBackupBusy(true, progress, backup, restore, status, "Preparing backup…");
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                new BackupService().backup(target, this::updateMessage);
                return null;
            }
        };
        task.messageProperty().addListener((obs, old, message) -> status.setText(message));
        task.setOnSucceeded(e -> {
            setBackupBusy(false, progress, backup, restore, status,
                    "Backup saved to " + target);
            if (after != null) after.run();
            AlertUtil.info(owner, "Backup complete",
                    "The database was saved to:\n" + target.toAbsolutePath());
        });
        task.setOnFailed(e -> {
            setBackupBusy(false, progress, backup, restore, status,
                    "Backup failed. See the message for details.");
            Throwable error = task.getException();
            AlertUtil.error(owner, "Backup failed",
                    error == null ? "Unknown error." : error.getMessage(), error);
        });
        Thread thread = new Thread(task, "deihs-backup");
        thread.setDaemon(true);
        thread.start();
    }

    private void runRestore(Path source, Label status, ProgressBar progress,
                            Button backup, Button restore, Window owner, Runnable after) {
        setBackupBusy(true, progress, backup, restore, status, "Preparing restore…");
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                new BackupService().restore(source, this::updateMessage);
                return null;
            }
        };
        task.messageProperty().addListener((obs, old, message) -> status.setText(message));
        task.setOnSucceeded(e -> {
            setBackupBusy(false, progress, backup, restore, status,
                    "Restore finished. Sign out and back in to reload the data.");
            if (after != null) after.run();
            AlertUtil.info(owner, "Restore complete",
                    "The database was restored from " + source.getFileName()
                            + ".\n\nSign out and sign in again so every screen reloads.");
        });
        task.setOnFailed(e -> {
            setBackupBusy(false, progress, backup, restore, status,
                    "Restore failed. See the message for details.");
            Throwable error = task.getException();
            AlertUtil.error(owner, "Restore failed",
                    error == null ? "Unknown error." : error.getMessage(), error);
        });
        Thread thread = new Thread(task, "deihs-restore");
        thread.setDaemon(true);
        thread.start();
    }

    private static void setBackupBusy(boolean busy, ProgressBar progress,
                                      Button backup, Button restore,
                                      Label status, String message) {
        backup.setDisable(busy);
        restore.setDisable(busy);
        progress.setVisible(busy);
        progress.setManaged(busy);
        progress.setProgress(ProgressBar.INDETERMINATE_PROGRESS);
        status.setText(message);
    }

    private static int themeIndex(String theme) {
        return switch (theme) {
            case "navy" -> 1;
            case "dark" -> 2;
            default -> 0;
        };
    }

    private static String themeKey(String label) {
        return switch (label == null ? "" : label) {
            case "Navy blue" -> "navy";
            case "Dark" -> "dark";
            default -> "green";
        };
    }

    private static String densityKey(String label) {
        return "Compact".equals(label) ? "compact" : "comfortable";
    }

    // ------------------------------------------------------------------
    // Placeholder for screens that are still being built
    // ------------------------------------------------------------------

    private Node placeholder(Nav nav) {
        String description = switch (nav.key()) {
            case "requests" -> "Search, filter, and open maintenance requests. Submit a new request and follow its progress.";
            case "tasks" -> "The tasks assigned to you, ordered by target date, with quick status updates.";
            case "facilities" -> "The facility registry with building, room, and condition information.";
            case "equipment" -> "Equipment inventory linked to the facility where each item is installed.";
            case "schedules" -> "Preventive maintenance schedule with due dates and assigned personnel.";
            case "users" -> "Create and manage accounts for administrators, maintenance staff, and teachers.";
            case "reports" -> "Request volume, repair costs, and downloadable PDF summaries.";
            case "audit" -> "A read-only record of sign-ins and important system changes.";
            default -> "";
        };

        Label heading = new Label(nav.title());
        heading.getStyleClass().add("page-h1");

        Label sub = new Label("This screen is next in the build queue.");
        sub.getStyleClass().add("page-sub");

        Label emptyTitle = new Label("Not built yet");
        emptyTitle.getStyleClass().add("empty-title");

        Label emptyText = new Label(description);
        emptyText.getStyleClass().add("empty-text");
        emptyText.setWrapText(true);
        emptyText.setMaxWidth(560);

        VBox card = new VBox(6, emptyTitle, emptyText);
        card.getStyleClass().add("card");

        VBox page = new VBox(10, heading, sub, card);
        page.getStyleClass().add("page");

        ScrollPane scroll = new ScrollPane(page);
        scroll.getStyleClass().add("page-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setMaxWidth(Double.MAX_VALUE);
        scroll.setMaxHeight(Double.MAX_VALUE);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        return scroll;
    }

    private Node errorView(String title, Exception e) {
        Label heading = new Label(title);
        heading.getStyleClass().add("page-h1");

        Label emptyTitle = new Label("This screen could not be opened");
        emptyTitle.getStyleClass().add("empty-title");

        Label emptyText = new Label(String.valueOf(e.getMessage()));
        emptyText.getStyleClass().add("empty-text");
        emptyText.setWrapText(true);

        VBox card = new VBox(6, emptyTitle, emptyText);
        card.getStyleClass().add("card");

        VBox page = new VBox(10, heading, card);
        page.getStyleClass().add("page");

        ScrollPane scroll = new ScrollPane(page);
        scroll.getStyleClass().add("page-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setMaxWidth(Double.MAX_VALUE);
        scroll.setMaxHeight(Double.MAX_VALUE);
        return scroll;
    }

    // ------------------------------------------------------------------
    // Session
    // ------------------------------------------------------------------

    @FXML
    private void onLogout() {
        Window owner = contentArea.getScene() == null
                ? null : contentArea.getScene().getWindow();
        boolean ok = AlertUtil.confirm(owner,
                "Sign out", "Sign out of the DEIHS Maintenance Management System?");
        if (!ok) {
            return;
        }
        performSignOut("Signed out.");
    }

    private void performSignOut(String message) {
        hidePopover();
        closeSettingsPanel();
        if (sessionGuardTimer != null) { sessionGuardTimer.stop(); sessionGuardTimer = null; }
        if (notificationTimer != null) { notificationTimer.stop(); notificationTimer = null; }
        Session.clear();
        activeShell = null;
        Parent login = ViewLoader.load("/com/deihs/mms/view/LoginView.fxml");
        Main.setRoot(login);
        if (message != null && !message.isBlank()) {
            System.out.println(message);
        }
    }

    private void checkSessionGuard() {
        if (!Session.isLoggedIn()) return;
        long idle = System.currentTimeMillis() - Session.lastActivityMs();
        if (idle >= IDLE_TIMEOUT_MS) {
            Platform.runLater(() -> {
                AlertUtil.warn(contentArea.getScene() == null ? null : contentArea.getScene().getWindow(),
                        "Session expired", "You were signed out after 15 minutes of inactivity.");
                performSignOut("Signed out due to inactivity.");
            });
            return;
        }
        User u = Session.get();
        Task<Boolean> t = new Task<>() {
            @Override protected Boolean call() throws Exception {
                return sessionUserDao.findById(u.id()).map(User::active).orElse(false);
            }
        };
        t.setOnSucceeded(e -> {
            if (Boolean.FALSE.equals(t.getValue()) && Session.isLoggedIn()) {
                AlertUtil.warn(contentArea.getScene() == null ? null : contentArea.getScene().getWindow(),
                        "Account deactivated", "Your account is no longer active. You have been signed out.");
                performSignOut("Signed out because account was deactivated.");
            }
        });
        Thread th = new Thread(t, "session-guard");
        th.setDaemon(true);
        th.start();
    }

    public String currentKey() {
        return currentKey;
    }

    // ------------------------------------------------------------------
    // Sidebar row
    // ------------------------------------------------------------------

    /**
     * One navigation row. The highlight is a separate region whose opacity is
     * animated, which gives a smooth hover without repainting the label.
     */
    private final class NavRow {

        private final String key;
        private final StackPane node;
        private final Region highlight;
        private final Region bar;
        private final FadeTransition hoverIn;
        private final FadeTransition hoverOut;
        private boolean active;

        NavRow(Nav nav) {
            key = nav.key();

            node = new StackPane();
            node.getStyleClass().add("nav-row");
            node.setAlignment(Pos.CENTER_LEFT);
            node.setMaxWidth(Double.MAX_VALUE);
            node.setFocusTraversable(false);

            highlight = new Region();
            highlight.getStyleClass().add("nav-highlight");
            highlight.setOpacity(0);
            highlight.setMouseTransparent(true);

            bar = new Region();
            bar.getStyleClass().add("nav-bar");
            bar.setVisible(false);
            bar.setMouseTransparent(true);
            StackPane.setAlignment(bar, Pos.CENTER_LEFT);

            StackPane iconHolder = new StackPane(Icons.of(nav.icon(), 16));
            iconHolder.setMinSize(24, 24);
            iconHolder.setPrefSize(24, 24);
            iconHolder.setMaxSize(24, 24);

            Label label = new Label(nav.title());
            label.getStyleClass().add("nav-label");
            label.setMaxWidth(Double.MAX_VALUE);
            bindSidebarReveal(label);

            HBox content = new HBox(12, iconHolder, label);
            content.setAlignment(Pos.CENTER_LEFT);
            content.setPadding(new Insets(0, 12, 0, 16));
            content.setMouseTransparent(true);

            node.getChildren().addAll(highlight, bar, content);
            node.setOnMouseClicked(e -> navigate(key));

            Tooltip tooltip = new Tooltip(nav.title());
            tooltip.setShowDelay(Duration.millis(400));
            Tooltip.install(node, tooltip);

            hoverIn = new FadeTransition(Duration.millis(110), highlight);
            hoverIn.setToValue(1);
            hoverOut = new FadeTransition(Duration.millis(160), highlight);
            hoverOut.setToValue(0);

            node.setOnMouseEntered(e -> {
                hoverOut.stop();
                hoverIn.playFromStart();
            });
            node.setOnMouseExited(e -> {
                hoverIn.stop();
                if (!active) {
                    hoverOut.playFromStart();
                }
            });
        }

        void setActive(boolean value) {
            active = value;
            node.getStyleClass().remove("nav-active");
            if (value) {
                node.getStyleClass().add("nav-active");
            }
            bar.setVisible(value);
            hoverOut.stop();
            if (value) {
                hoverIn.stop();
                highlight.setOpacity(1);
            } else if (!node.isHover()) {
                hoverOut.playFromStart();
            }
        }
    }
}
