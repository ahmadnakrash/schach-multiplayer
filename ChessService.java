package de.ahmadnakrash.chess;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.move.Move;

import java.util.ArrayList;
import java.util.List;

/** Small, testable wrapper around chesslib's full legal chess rules. */
public final class ChessService {
    private Board board = new Board();
    private final List<String> moves = new ArrayList<>();

    public Board board() {
        return board;
    }

    public String fen() {
        return board.getFen();
    }

    public List<Move> legalMoves() {
        return new ArrayList<>(board.legalMoves());
    }

    public List<String> moveHistory() {
        return List.copyOf(moves);
    }

    public boolean isWhiteToMove() {
        return board.getSideToMove() == Side.WHITE;
    }

    public boolean isGameOver() {
        return board.isMated() || board.isDraw() || board.isStaleMate();
    }

    public String status() {
        if (board.isMated()) {
            return "Checkmate — " + (board.getSideToMove() == Side.WHITE ? "Black" : "White") + " wins.";
        }
        if (board.isStaleMate()) return "Draw — stalemate.";
        if (board.isDraw()) return "Draw.";
        return (isWhiteToMove() ? "White" : "Black") + " to move"
                + (board.isKingAttacked() ? " · Check" : "");
    }

    public boolean play(Move move) {
        if (move == null || !board.legalMoves().contains(move)) return false;
        boolean ok = board.doMove(move);
        if (ok) moves.add(move.toString());
        return ok;
    }

    public void undo() {
        if (moves.isEmpty()) return;
        board.undoMove();
        moves.remove(moves.size() - 1);
    }

    public void restart() {
        board = new Board();
        moves.clear();
    }

    public String sanLike(Move move) {
        return move.toString();
    }
}
