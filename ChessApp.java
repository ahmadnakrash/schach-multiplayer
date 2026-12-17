package de.ahmadnakrash.chess;

import com.github.bhlangonijr.chesslib.move.Move;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;

public class ChessApp extends Application {
    private static final String[] WHITE = {"♙", "♘", "♗", "♖", "♕", "♔"};
    private static final String[] BLACK = {"♟", "♞", "♝", "♜", "♛", "♚"};
    private static final String LIGHT = "#F0D9B5";
    private static final String DARK = "#B58863";
    private static final String COMPUTER = "Play against computer";
    private static final String LOCAL = "Two players";
    private static final String NETWORK = "Play over network";

    private final ChessService localGame = new ChessService();
    private final ChessService networkGame = new ChessService();
    private final ChessAI ai = new ChessAI(3);
    private final Button[][] squares = new Button[8][8];
    private final Label status = new Label();
    private final Label moveCount = new Label();
    private final VBox historyBox = new VBox(5);
    private final ComboBox<String> mode = new ComboBox<>();
    private final Button undoButton = new Button("↶ Undo");
    private final Button restartButton = new Button("⟳ Restart");
    private final Button hostButton = new Button("Host");
    private final Button joinButton = new Button("Join");
    private final Button disconnectButton = new Button("Disconnect");
    private final TextField address = new TextField();
    private final TextField port = new TextField(Integer.toString(ChessConnection.DEFAULT_PORT));
    private final Label connectionStatus = new Label();
    private final VBox networkControls = new VBox(8);
    private ChessService game = localGame;
    private ChessConnection connection;
    private boolean networkReady;
    private boolean playBlack;
    private String selected;
    private List<Move> selectedMoves = List.of();

    private final ChessConnection.Listener networkListener = new ChessConnection.Listener() {
        @Override
        public void waiting(ChessConnection source, String addresses, int listeningPort) {
            updateConnection(source, () -> {
                String shareAddress = addresses.isEmpty() ? "127.0.0.1 for a local test" : addresses;
                connectionStatus.setText("Waiting on port " + listeningPort + ". Share your IP: " + shareAddress);
            });
        }

        @Override
        public void connected(ChessConnection source) {
            updateConnection(source, () -> {
                networkGame.restart();
                networkReady = true;
                playBlack = !source.isHost();
                connectionStatus.setText(playBlack ? "Connected · You play Black" : "Connected · You play White");
                clearSelection();
                render();
            });
        }

        @Override
        public void received(ChessConnection source, String move) throws InterruptedException {
            // Apply one move at a time on JavaFX before reading another from the socket.
            CountDownLatch applied = new CountDownLatch(1);
            Platform.runLater(() -> {
                try {
                    if (connection == source) receiveMove(move);
                } finally {
                    applied.countDown();
                }
            });
            applied.await();
        }

        @Override
        public void disconnected(ChessConnection source, String message) {
            updateConnection(source, () -> disconnect(message));
        }
    };

    @Override
    public void start(Stage stage) {
        Label title = new Label("♟  Java Chess AI");
        title.setFont(Font.font("System", 26));
        VBox heading = new VBox(title);
        heading.setPadding(new Insets(0, 0, 14, 0));

        GridPane board = new GridPane();
        board.setHgap(0);
        board.setVgap(0);
        board.setStyle("-fx-border-color: #334155; -fx-border-width: 3;");
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                Button button = new Button();
                button.setMinSize(58, 58);
                button.setPrefSize(72, 72);
                button.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
                button.setPadding(Insets.EMPTY);
                final int row = r, col = c;
                button.setOnAction(e -> onSquare(row, col));
                squares[r][c] = button;
                board.add(button, c, r);
                GridPane.setHgrow(button, Priority.ALWAYS);
                GridPane.setVgrow(button, Priority.ALWAYS);
            }
        }
        board.setMaxWidth(576);
        board.setMaxHeight(576);

        status.setFont(Font.font("System", 15));
        status.setWrapText(true);
        moveCount.setStyle("-fx-text-fill: #64748b;");

        mode.getItems().addAll(COMPUTER, LOCAL, NETWORK);
        mode.setValue(COMPUTER);
        mode.setMaxWidth(Double.MAX_VALUE);
        mode.setOnAction(e -> {
            game = isNetworkMode() ? networkGame : localGame;
            clearSelection();
            render();
            if (isComputerMode()) Platform.runLater(this::computerMove);
        });

        undoButton.setOnAction(e -> undo());
        restartButton.setOnAction(e -> {
            game.restart();
            clearSelection();
            render();
        });

        address.setPromptText("Host IP address");
        address.setAccessibleText("Host IP address");
        port.setPromptText("Port");
        port.setAccessibleText("Port");
        port.setPrefColumnCount(5);
        port.setMinWidth(64);
        HBox endpoint = new HBox(6, address, port);
        HBox.setHgrow(address, Priority.ALWAYS);
        hostButton.setOnAction(e -> connect(true));
        joinButton.setOnAction(e -> connect(false));
        address.setOnAction(e -> joinButton.fire());
        disconnectButton.setOnAction(e -> disconnect("Disconnected."));
        connectionStatus.setWrapText(true);
        networkControls.getChildren().addAll(endpoint, new HBox(6, hostButton, joinButton, disconnectButton),
                connectionStatus);

        HBox actions = new HBox(8, undoButton, restartButton);
        actions.setAlignment(Pos.CENTER_LEFT);
        ScrollPane history = new ScrollPane(historyBox);
        history.setFitToWidth(true);
        VBox.setVgrow(history, Priority.ALWAYS);
        VBox sidePanel = new VBox(12,
                new Label("GAME STATUS"), status, mode, networkControls, actions,
                new Label("MOVE HISTORY"), moveCount, history);
        sidePanel.setPadding(new Insets(16));
        sidePanel.setPrefWidth(260);
        sidePanel.setStyle("-fx-background-color: #F8FAFC; -fx-background-radius: 12;");

        HBox content = new HBox(18, board, sidePanel);
        content.setAlignment(Pos.TOP_CENTER);
        HBox.setHgrow(board, Priority.ALWAYS);

        BorderPane root = new BorderPane();
        root.setPadding(new Insets(22));
        root.setTop(heading);
        root.setCenter(content);
        root.setStyle("-fx-background-color: #E2E8F0;");

        Scene scene = new Scene(root, 940, 700);
        stage.setTitle("Java Chess AI");
        stage.setMinWidth(760);
        stage.setMinHeight(620);
        stage.setScene(scene);
        render();
        stage.show();
    }

    @Override
    public void stop() {
        if (connection != null) connection.close();
    }

    private boolean isComputerMode() {
        return COMPUTER.equals(mode.getValue());
    }

    private boolean isNetworkMode() {
        return NETWORK.equals(mode.getValue());
    }

    private boolean isNetworkTurn() {
        return game.isWhiteToMove() != playBlack;
    }

    private void connect(boolean host) {
        if (connection != null) return;
        int selectedPort;
        try {
            selectedPort = Integer.parseInt(port.getText().strip());
        } catch (NumberFormatException e) {
            selectedPort = 0;
        }
        if (selectedPort < 1 || selectedPort > 65535) {
            connectionStatus.setText("Enter a port between 1 and 65535.");
            return;
        }
        String hostAddress = address.getText().strip();
        if (!host && hostAddress.isEmpty()) {
            connectionStatus.setText("Enter the host's IP address.");
            return;
        }
        try {
            connection = new ChessConnection(host, hostAddress, selectedPort, networkListener);
            connectionStatus.setText(host ? "Starting host…" : "Connecting…");
            render();
            connection.start();
        } catch (IOException e) {
            disconnect("Could not start the connection: " + e.getMessage());
        }
    }

    private void updateConnection(ChessConnection source, Runnable action) {
        Platform.runLater(() -> {
            if (connection == source) action.run();
        });
    }

    private void disconnect(String message) {
        if (connection != null) connection.close();
        connection = null;
        networkReady = false;
        connectionStatus.setText(message);
        clearSelection();
        render();
    }

    private void receiveMove(String notation) {
        if (!networkReady || isNetworkTurn() || game.isGameOver()) {
            disconnect("Received a move out of turn.");
            return;
        }
        Move move = game.legalMoves().stream()
                .filter(candidate -> candidate.toString().equals(notation))
                .findFirst().orElse(null);
        if (!game.play(move)) {
            disconnect("Your friend sent an illegal move.");
            return;
        }
        clearSelection();
        render();
    }

    private void clearSelection() {
        selected = null;
        selectedMoves = List.of();
    }

    private int boardIndex(int visualIndex) {
        return isNetworkMode() && playBlack ? 7 - visualIndex : visualIndex;
    }

    private void onSquare(int visualRow, int visualCol) {
        if (game.isGameOver()) return;
        if (isNetworkMode() && (!networkReady || !isNetworkTurn())) return;
        if (isComputerMode() && !game.isWhiteToMove()) return;

        int row = boardIndex(visualRow);
        int col = boardIndex(visualCol);
        String target = squareName(row, col);
        String piece = pieceAt(game.fen(), row, col);
        if (selected == null) {
            if (piece.isEmpty() || !isCurrentPlayersPiece(piece)) return;
            select(target);
            return;
        }

        Move chosen = selectedMoves.stream()
                .filter(m -> m.toString().substring(2, 4).equals(target))
                .findFirst().orElse(null);

        if (chosen != null && game.play(chosen)) {
            if (isNetworkMode()) connection.send(chosen.toString());
            clearSelection();
            render();
            if (isComputerMode()) Platform.runLater(this::computerMove);
            return;
        }

        if (!piece.isEmpty() && isCurrentPlayersPiece(piece)) select(target);
        else {
            clearSelection();
            render();
        }
    }

    private boolean isCurrentPlayersPiece(String piece) {
        boolean whitePiece = Character.isUpperCase(piece.charAt(0));
        return whitePiece == game.isWhiteToMove();
    }

    private void select(String square) {
        selected = square;
        selectedMoves = game.legalMoves().stream()
                .filter(m -> m.toString().startsWith(square))
                .toList();
        render();
    }

    private void computerMove() {
        if (!isComputerMode() || game.isGameOver() || game.isWhiteToMove()) return;
        Move move = ai.chooseMove(game.board());
        if (move != null) game.play(move);
        clearSelection();
        render();
    }

    private void undo() {
        if (game.moveHistory().isEmpty()) return;
        game.undo();
        if (isComputerMode()
                && !game.isWhiteToMove() && !game.moveHistory().isEmpty()) {
            game.undo();
        }
        clearSelection();
        render();
    }

    private void render() {
        String fen = game.fen();
        List<String> legalTargets = selectedMoves.stream()
                .map(m -> m.toString().substring(2, 4)).toList();
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                Button b = squares[r][c];
                int row = boardIndex(r);
                int col = boardIndex(c);
                String sq = squareName(row, col);
                String piece = pieceAt(fen, row, col);
                b.setText(piece.isEmpty() ? "" : glyph(piece.charAt(0)));
                String bg = ((r + c) % 2 == 0) ? LIGHT : DARK;
                if (sq.equals(selected)) bg = "#F6F669";
                else if (legalTargets.contains(sq)) bg = "#A7D7A9";
                b.setStyle("-fx-background-color: " + bg + "; -fx-background-radius: 0;"
                        + "-fx-border-radius: 0; -fx-text-fill: "
                        + (piece.isEmpty() ? "#111827" : (Character.isUpperCase(piece.charAt(0)) ? "#FFFFFF" : "#111111"))
                        + "; -fx-font-size: 38px; -fx-font-family: 'DejaVu Sans', 'Arial Unicode MS';");
                b.setTooltip(new javafx.scene.control.Tooltip(sq));
            }
        }
        networkControls.setVisible(isNetworkMode());
        networkControls.setManaged(isNetworkMode());
        boolean connectingOrConnected = connection != null;
        mode.setDisable(connectingOrConnected);
        hostButton.setDisable(connectingOrConnected);
        joinButton.setDisable(connectingOrConnected);
        address.setDisable(connectingOrConnected);
        port.setDisable(connectingOrConnected);
        disconnectButton.setDisable(!connectingOrConnected);
        undoButton.setDisable(isNetworkMode());
        restartButton.setDisable(isNetworkMode());
        status.setText(isNetworkMode() && !networkReady ? "No active match." : game.status());
        historyBox.getChildren().clear();
        List<String> moves = game.moveHistory();
        moveCount.setText(moves.size() + " half-moves");
        for (int i = 0; i < moves.size(); i += 2) {
            String white = moves.get(i);
            String black = i + 1 < moves.size() ? moves.get(i + 1) : "…";
            Label row = new Label(String.format(Locale.ROOT, "%2d.  %-8s %s", i / 2 + 1, white, black));
            row.setFont(Font.font("Monospaced", 12));
            historyBox.getChildren().add(row);
        }
        if (historyBox.getChildren().isEmpty()) historyBox.getChildren().add(new Label("No moves yet."));
    }

    private static String squareName(int row, int col) {
        return "" + (char) ('a' + col) + (8 - row);
    }

    private static String pieceAt(String fen, int targetRow, int targetCol) {
        String[] parts = fen.split(" ");
        String[] rows = parts[0].split("/");
        int col = 0;
        for (int r = 0; r < rows.length; r++) {
            col = 0;
            for (char c : rows[r].toCharArray()) {
                if (Character.isDigit(c)) {
                    col += c - '0';
                } else {
                    if (r == targetRow && col == targetCol) return String.valueOf(c);
                    col++;
                }
            }
        }
        return "";
    }

    private static String glyph(char piece) {
        String pieces = "pnbrqk";
        int idx = pieces.indexOf(Character.toLowerCase(piece));
        if (idx < 0) return "";
        return Character.isUpperCase(piece) ? WHITE[idx] : BLACK[idx];
    }

    public static void main(String[] args) {
        launch(args);
    }
}
