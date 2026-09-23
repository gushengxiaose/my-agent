package com.cyong.myagent.desktop;

import com.cyong.myagent.MyAgentApplication;
import javafx.animation.Interpolator;
import javafx.animation.PauseTransition;
import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.concurrent.Worker;
import javafx.geometry.Rectangle2D;
import javafx.scene.Cursor;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.shape.Circle;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.web.WebView;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.File;
import java.net.URL;

public class MyAgentDesktopApplication extends Application {

    private static final double DEFAULT_PET_SIZE = 170;
    private static final double DOCKED_PET_SIZE = 76;
    private static final double EDGE_SNAP_DISTANCE = 22;
    /** 从停靠恢复时离开吸附区的安全边距，避免恢复后一拖动就被重新吸附停靠 */
    private static final double DOCK_RESTORE_MARGIN = EDGE_SNAP_DISTANCE + 24;
    private static final double DOCK_PAUSE_MILLIS = 620;
    private static final double DOCK_ANIMATION_MILLIS = 220;
    private static final double HOVER_RETRACT_DELAY_MILLIS = 420;
    private static final double CHAT_WIDTH = 1180;
    private static final double CHAT_HEIGHT = 760;
    private static final double DRAG_THRESHOLD = 4;

    private ConfigurableApplicationContext springContext;
    private RuntimeException startupFailure;
    private Stage petStage;
    private Stage chatStage;
    private Image petImage;
    private Image dockImage;
    private ImageView petView;
    private StackPane petRoot;
    private double petSize = DEFAULT_PET_SIZE;
    private boolean docked;
    private DockEdge dockEdge;
    private boolean docking;
    private boolean ballRetracted;
    private AnimationTimer dockAnimation;
    private PauseTransition dockPause;
    private boolean restoreDockOnRelease;
    private double dragOffsetX;
    private double dragOffsetY;
    private double pressScreenX;
    private double pressScreenY;
    private boolean dragged;
    private boolean exiting;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void init() {
        try {
            springContext = new SpringApplicationBuilder(MyAgentApplication.class)
                    .headless(false)
                    .run();
        } catch (RuntimeException exception) {
            startupFailure = exception;
        }
    }

    @Override
    public void start(Stage primaryStage) {
        if (startupFailure != null) {
            showStartupFailure(startupFailure);
            Platform.exit();
            return;
        }

        Platform.setImplicitExit(false);
        petImage = loadPetImage();
        dockImage = loadDockImage();
        chatStage = createChatStage(resolveServerPort());
        petStage = primaryStage;
        configurePetStage();
    }

    private Stage createChatStage(int serverPort) {
        WebView webView = new WebView();
        webView.setContextMenuEnabled(false);
        webView.setFocusTraversable(true);
        webView.getEngine().setUserDataDirectory(resolveWebViewDataDirectory());
        webView.getEngine().load("http://127.0.0.1:" + serverPort + "/?desktop=1&ui=20260823-1");

        ProgressIndicator progressIndicator = new ProgressIndicator();
        progressIndicator.setMaxSize(44, 44);
        StackPane loadingLayer = new StackPane(progressIndicator);
        loadingLayer.setStyle("-fx-background-color: white;");

        webView.getEngine().getLoadWorker().stateProperty().addListener((observable, oldState, newState) -> {
            boolean loading = newState == Worker.State.SCHEDULED || newState == Worker.State.RUNNING;
            loadingLayer.setVisible(loading);
            loadingLayer.setManaged(loading);
            if (newState == Worker.State.SUCCEEDED) {
                refreshWebViewLayout(webView);
            }
        });

        StackPane root = new StackPane(webView, loadingLayer);
        Scene scene = new Scene(root, CHAT_WIDTH, CHAT_HEIGHT);
        scene.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                chatStage.hide();
            }
        });

        Stage stage = new Stage();
        stage.setTitle(" ");
        stage.getIcons().add(petImage);
        stage.setMinWidth(900);
        stage.setMinHeight(620);
        stage.setScene(scene);
        stage.setOnShown(event -> refreshWebViewLayout(webView));
        stage.widthProperty().addListener((observable, oldValue, newValue) -> refreshWebViewLayout(webView));
        stage.heightProperty().addListener((observable, oldValue, newValue) -> refreshWebViewLayout(webView));
        stage.setOnCloseRequest(event -> {
            event.consume();
            stage.hide();
        });
        return stage;
    }

    private void refreshWebViewLayout(WebView webView) {
        if (webView.getEngine().getLoadWorker().getState() != Worker.State.SUCCEEDED) {
            return;
        }

        Platform.runLater(() -> {
            webView.requestLayout();
            webView.getEngine().executeScript("(() => {"
                    + "document.documentElement.classList.add('desktop-webview');"
                    + "void document.body.offsetHeight;"
                    + "window.dispatchEvent(new Event('resize'));"
                    + "requestAnimationFrame(() => {"
                    + "void document.body.offsetHeight;"
                    + "window.dispatchEvent(new Event('resize'));"
                    + "});"
                    + "})();");
        });
    }

    private void configurePetStage() {
        petView = new ImageView();
        petView.setPreserveRatio(true);
        petView.setSmooth(true);

        petRoot = new StackPane(petView);
        petRoot.setCursor(Cursor.HAND);
        petRoot.setStyle("-fx-background-color: transparent;");
        configurePetMouseActions(petRoot);
        configurePetContextMenu(petRoot);

        Scene scene = new Scene(petRoot, petSize, petSize, Color.TRANSPARENT);
        petStage.initStyle(StageStyle.TRANSPARENT);
        petStage.setTitle("my-agent");
        petStage.getIcons().add(petImage);
        petStage.setAlwaysOnTop(true);
        petStage.setResizable(false);
        petStage.setScene(scene);
        petStage.setOnCloseRequest(event -> {
            if (!exiting) {
                event.consume();
                exitApplication();
            }
        });
        applyPetVisual(false);
        petStage.show();
        placePetAtBottomRight();
    }

    private void configurePetMouseActions(StackPane root) {
        root.setOnMouseMoved(event -> {
            if (docked && ballRetracted && !docking) {
                revealDockedBall();
            }
            root.setCursor(Cursor.HAND);
        });

        root.setOnMouseEntered(event -> {
            if (docked && !docking && dockPause != null) {
                dockPause.stop();
                dockPause = null;
            }
            if (docked && ballRetracted) {
                revealDockedBall();
            }
        });

        root.setOnMouseExited(event -> scheduleDockRetraction());

        root.setOnMousePressed(event -> {
            if (event.getButton() != MouseButton.PRIMARY) {
                return;
            }
            if (docked) {
                stopDockAnimation();
                restoreDockOnRelease = true;
                dragged = true;
                return;
            }

            dragOffsetX = event.getScreenX() - petStage.getX();
            dragOffsetY = event.getScreenY() - petStage.getY();
            pressScreenX = event.getScreenX();
            pressScreenY = event.getScreenY();
            dragged = false;
            root.setCursor(Cursor.CLOSED_HAND);
        });

        root.setOnMouseDragged(event -> {
            if (!event.isPrimaryButtonDown() || docked || restoreDockOnRelease) {
                return;
            }

            if (Math.hypot(event.getScreenX() - pressScreenX, event.getScreenY() - pressScreenY)
                    >= DRAG_THRESHOLD) {
                dragged = true;
            }
            petStage.setX(event.getScreenX() - dragOffsetX);
            petStage.setY(event.getScreenY() - dragOffsetY);
            snapToEdgeIfNeeded();
        });

        root.setOnMouseReleased(event -> {
            if (restoreDockOnRelease) {
                restoreDockOnRelease = false;
                restorePetFromDock();
                root.setCursor(Cursor.HAND);
                return;
            }

            root.setCursor(Cursor.HAND);
            if (event.getButton() == MouseButton.PRIMARY && !dragged) {
                toggleChatWindow();
            } else if (event.getButton() == MouseButton.PRIMARY) {
                snapToEdgeIfNeeded();
            }
        });
    }

    private void configurePetContextMenu(StackPane root) {
        MenuItem openChat = new MenuItem("打开对话");
        openChat.setOnAction(event -> showChatWindow());

        MenuItem restore = new MenuItem("恢复完整桌宠");
        restore.setOnAction(event -> restorePetFromDock());

        MenuItem exit = new MenuItem("退出 my-agent");
        exit.setOnAction(event -> exitApplication());

        ContextMenu contextMenu = new ContextMenu(openChat, restore, exit);
        root.setOnContextMenuRequested(event ->
                contextMenu.show(root, event.getScreenX(), event.getScreenY()));
    }

    private void toggleChatWindow() {
        if (chatStage.isShowing()) {
            chatStage.hide();
        } else {
            showChatWindow();
        }
    }

    private void showChatWindow() {
        if (!chatStage.isShowing()) {
            chatStage.show();
            chatStage.centerOnScreen();
        }
        chatStage.toFront();
        chatStage.requestFocus();
    }

    private void placePetAtBottomRight() {
        Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
        petStage.setX(bounds.getMaxX() - petSize - 24);
        petStage.setY(bounds.getMaxY() - petSize - 24);
    }

    private int resolveServerPort() {
        if (springContext instanceof WebServerApplicationContext webContext) {
            return webContext.getWebServer().getPort();
        }
        throw new IllegalStateException("Spring Boot WebServer 未启动");
    }

    private Image loadPetImage() {
        URL resource = MyAgentDesktopApplication.class.getResource("/static/assets/pet.gif");
        if (resource == null) {
            throw new IllegalStateException("找不到桌宠资源: /static/assets/pet.gif");
        }
        return new Image(resource.toExternalForm(), 0, 0, true, true, true);
    }

    private Image loadDockImage() {
        URL resource = MyAgentDesktopApplication.class.getResource("/fig1.jpg");
        if (resource == null) {
            throw new IllegalStateException("找不到收纳桌宠资源: /fig1.jpg");
        }
        return new Image(resource.toExternalForm(), 0, 0, true, true, true);
    }

    private void applyPetVisual(boolean compact) {
        double size = compact ? DOCKED_PET_SIZE : petSize;
        petView.setImage(compact ? dockImage : petImage);
        petView.setFitWidth(size);
        petView.setFitHeight(size);
        petView.setClip(compact ? new Circle(size / 2, size / 2, size / 2 - 1) : null);
        petRoot.setPrefSize(size, size);
        petRoot.setMinSize(size, size);
        petRoot.setMaxSize(size, size);
        petStage.setWidth(size);
        petStage.setHeight(size);
    }

    private void snapToEdgeIfNeeded() {
        if (docked) {
            return;
        }

        Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
        double left = Math.max(0, petStage.getX() - bounds.getMinX());
        double right = Math.max(0, bounds.getMaxX() - (petStage.getX() + petStage.getWidth()));
        double top = Math.max(0, petStage.getY() - bounds.getMinY());
        double bottom = Math.max(0, bounds.getMaxY() - (petStage.getY() + petStage.getHeight()));
        double nearest = Math.min(Math.min(left, right), Math.min(top, bottom));
        if (nearest > EDGE_SNAP_DISTANCE) {
            return;
        }

        if (nearest == left) {
            dockEdge = DockEdge.LEFT;
        } else if (nearest == right) {
            dockEdge = DockEdge.RIGHT;
        } else if (nearest == top) {
            dockEdge = DockEdge.TOP;
        } else {
            dockEdge = DockEdge.BOTTOM;
        }

        docked = true;
        ballRetracted = false;
        docking = true;
        applyPetVisual(true);
        positionDockedBall(false);

        dockPause = new PauseTransition(Duration.millis(DOCK_PAUSE_MILLIS));
        dockPause.setOnFinished(event -> animateDockPosition(true));
        dockPause.play();
    }

    private void positionDockedBall(boolean retracted) {
        petStage.setX(dockTargetX(retracted));
        petStage.setY(dockTargetY(retracted));
    }

    private double dockTargetX(boolean retracted) {
        Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
        double currentX = petStage.getX();
        return switch (dockEdge) {
            case LEFT -> retracted ? bounds.getMinX() - DOCKED_PET_SIZE / 2 : bounds.getMinX();
            case RIGHT -> retracted
                    ? bounds.getMaxX() - DOCKED_PET_SIZE / 2
                    : bounds.getMaxX() - DOCKED_PET_SIZE;
            default -> clamp(currentX, bounds.getMinX(), bounds.getMaxX() - DOCKED_PET_SIZE);
        };
    }

    private double dockTargetY(boolean retracted) {
        Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
        double currentY = petStage.getY();
        return switch (dockEdge) {
            case TOP -> retracted ? bounds.getMinY() - DOCKED_PET_SIZE / 2 : bounds.getMinY();
            case BOTTOM -> retracted
                    ? bounds.getMaxY() - DOCKED_PET_SIZE / 2
                    : bounds.getMaxY() - DOCKED_PET_SIZE;
            default -> clamp(currentY, bounds.getMinY(), bounds.getMaxY() - DOCKED_PET_SIZE);
        };
    }

    private void animateDockPosition(boolean retracted) {
        if (!docked) {
            return;
        }
        stopDockAnimation();
        docking = true;
        ballRetracted = retracted;
        double startX = petStage.getX();
        double startY = petStage.getY();
        double targetX = dockTargetX(retracted);
        double targetY = dockTargetY(retracted);
        AnimationTimer animation = new AnimationTimer() {
            private long startedAt = -1;

            @Override
            public void handle(long now) {
                if (startedAt < 0) {
                    startedAt = now;
                }
                double progress = Math.min(1.0,
                        (now - startedAt) / 1_000_000.0 / DOCK_ANIMATION_MILLIS);
                double easedProgress = Interpolator.EASE_BOTH.interpolate(0.0, 1.0, progress);
                petStage.setX(startX + (targetX - startX) * easedProgress);
                petStage.setY(startY + (targetY - startY) * easedProgress);
                if (progress >= 1.0) {
                    stop();
                    dockAnimation = null;
                    docking = false;
                    ballRetracted = retracted;
                }
            }
        };
        dockAnimation = animation;
        animation.start();
    }

    private void revealDockedBall() {
        if (!docked) {
            return;
        }
        if (dockPause != null) {
            dockPause.stop();
            dockPause = null;
        }
        animateDockPosition(false);
    }

    private void scheduleDockRetraction() {
        if (!docked || docking || ballRetracted || restoreDockOnRelease) {
            return;
        }
        if (dockPause != null) {
            dockPause.stop();
        }
        dockPause = new PauseTransition(Duration.millis(HOVER_RETRACT_DELAY_MILLIS));
        dockPause.setOnFinished(event -> animateDockPosition(true));
        dockPause.play();
    }

    private void stopDockAnimation() {
        if (dockPause != null) {
            dockPause.stop();
            dockPause = null;
        }
        if (dockAnimation != null) {
            dockAnimation.stop();
            dockAnimation = null;
        }
    }

    private void restorePetFromDock() {
        if (!docked) {
            return;
        }
        stopDockAnimation();
        Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
        DockEdge edge = dockEdge;
        docked = false;
        docking = false;
        ballRetracted = false;
        applyPetVisual(false);
        switch (edge) {
            case LEFT -> {
                petStage.setX(bounds.getMinX() + DOCK_RESTORE_MARGIN);
                petStage.setY(clamp(petStage.getY(), bounds.getMinY() + 8, bounds.getMaxY() - petSize - 8));
            }
            case RIGHT -> {
                petStage.setX(bounds.getMaxX() - petSize - DOCK_RESTORE_MARGIN);
                petStage.setY(clamp(petStage.getY(), bounds.getMinY() + 8, bounds.getMaxY() - petSize - 8));
            }
            case TOP -> {
                petStage.setX(clamp(petStage.getX(), bounds.getMinX() + 8, bounds.getMaxX() - petSize - 8));
                petStage.setY(bounds.getMinY() + DOCK_RESTORE_MARGIN);
            }
            case BOTTOM -> {
                petStage.setX(clamp(petStage.getX(), bounds.getMinX() + 8, bounds.getMaxX() - petSize - 8));
                petStage.setY(bounds.getMaxY() - petSize - DOCK_RESTORE_MARGIN);
            }
        }
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private enum DockEdge { LEFT, RIGHT, TOP, BOTTOM }

    private File resolveWebViewDataDirectory() {
        String configuredDirectory = System.getenv("MY_AGENT_DATA_DIR");
        File dataDirectory = configuredDirectory == null || configuredDirectory.isBlank()
                ? new File(System.getProperty("user.dir"), "data")
                : new File(configuredDirectory);
        return new File(dataDirectory, "webview");
    }

    private void showStartupFailure(RuntimeException exception) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("my-agent 启动失败");
        alert.setHeaderText("桌面应用无法启动");
        alert.setContentText("请确认 8010 端口未被占用，并检查模型配置。\n\n" + rootCauseMessage(exception));
        alert.showAndWait();
    }

    private String rootCauseMessage(Throwable throwable) {
        Throwable cause = throwable;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }

    private void exitApplication() {
        if (exiting) {
            return;
        }
        exiting = true;
        if (chatStage != null) {
            chatStage.close();
        }
        if (petStage != null) {
            petStage.close();
        }
        if (springContext != null && springContext.isActive()) {
            springContext.close();
        }
        Platform.exit();
    }

    @Override
    public void stop() {
        if (springContext != null && springContext.isActive()) {
            springContext.close();
        }
    }
}
