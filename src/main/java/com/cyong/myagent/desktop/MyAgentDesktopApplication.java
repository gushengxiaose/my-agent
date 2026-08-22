package com.cyong.myagent.desktop;

import com.cyong.myagent.MyAgentApplication;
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
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.web.WebView;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.File;
import java.net.URL;

public class MyAgentDesktopApplication extends Application {

    private static final double PET_SIZE = 170;
    private static final double CHAT_WIDTH = 1180;
    private static final double CHAT_HEIGHT = 760;
    private static final double DRAG_THRESHOLD = 4;

    private ConfigurableApplicationContext springContext;
    private RuntimeException startupFailure;
    private Stage petStage;
    private Stage chatStage;
    private Image petImage;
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
        chatStage = createChatStage(resolveServerPort());
        petStage = primaryStage;
        configurePetStage();
    }

    private Stage createChatStage(int serverPort) {
        WebView webView = new WebView();
        webView.setContextMenuEnabled(false);
        webView.setFocusTraversable(true);
        webView.getEngine().setUserDataDirectory(resolveWebViewDataDirectory());
        webView.getEngine().load("http://127.0.0.1:" + serverPort + "/?desktop=1&ui=20260820-3");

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
        stage.setTitle("my-agent - Java 面试桌宠");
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
        ImageView petView = new ImageView(petImage);
        petView.setFitWidth(PET_SIZE);
        petView.setFitHeight(PET_SIZE);
        petView.setPreserveRatio(true);
        petView.setSmooth(true);

        StackPane root = new StackPane(petView);
        root.setCursor(Cursor.HAND);
        root.setStyle("-fx-background-color: transparent; -fx-padding: 4;");
        configurePetMouseActions(root);
        configurePetContextMenu(root);

        Scene scene = new Scene(root, PET_SIZE, PET_SIZE, Color.TRANSPARENT);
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
        petStage.show();
        placePetAtBottomRight();
    }

    private void configurePetMouseActions(StackPane root) {
        root.setOnMousePressed(event -> {
            if (event.getButton() != MouseButton.PRIMARY) {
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
            if (!event.isPrimaryButtonDown()) {
                return;
            }
            if (Math.hypot(event.getScreenX() - pressScreenX, event.getScreenY() - pressScreenY)
                    >= DRAG_THRESHOLD) {
                dragged = true;
            }
            petStage.setX(event.getScreenX() - dragOffsetX);
            petStage.setY(event.getScreenY() - dragOffsetY);
        });

        root.setOnMouseReleased(event -> {
            root.setCursor(Cursor.HAND);
            if (event.getButton() == MouseButton.PRIMARY && !dragged) {
                toggleChatWindow();
            }
        });
    }

    private void configurePetContextMenu(StackPane root) {
        MenuItem openChat = new MenuItem("打开对话");
        openChat.setOnAction(event -> showChatWindow());

        MenuItem exit = new MenuItem("退出 my-agent");
        exit.setOnAction(event -> exitApplication());

        ContextMenu contextMenu = new ContextMenu(openChat, exit);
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
        petStage.setX(bounds.getMaxX() - PET_SIZE - 24);
        petStage.setY(bounds.getMaxY() - PET_SIZE - 24);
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
        return new Image(resource.toExternalForm(), PET_SIZE, PET_SIZE, true, true, true);
    }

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
