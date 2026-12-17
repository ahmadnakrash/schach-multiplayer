package de.ahmadnakrash.chess;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.move.Move;

import java.util.Comparator;
import java.util.List;

/** A compact material-evaluation chess AI using negamax Minimax and alpha-beta pruning. */
public final class ChessAI {
    private static final int MATE = 100_000;
    private final int depth;

    public ChessAI(int depth) {
        this.depth = Math.max(1, Math.min(depth, 4));
    }

    public Move chooseMove(Board board) {
        List<Move> legal = board.legalMoves();
        if (legal.isEmpty()) return null;
        // Captures first generally improves alpha-beta pruning.
        legal.sort(Comparator.comparingInt((Move m) -> captureOrder(board, m)).reversed());
        Move best = legal.get(0);
        int bestScore = Integer.MIN_VALUE + 1;
        int alpha = Integer.MIN_VALUE + 1;
        int beta = Integer.MAX_VALUE;
        for (Move move : legal) {
            if (!board.doMove(move)) continue;
            int score = -search(board, depth - 1, -beta, -alpha, 1);
            board.undoMove();
            if (score > bestScore) {
                bestScore = score;
                best = move;
            }
            alpha = Math.max(alpha, score);
        }
        return best;
    }

    private int search(Board board, int remaining, int alpha, int beta, int ply) {
        if (board.isMated()) return -MATE + ply;
        if (board.isDraw() || board.isStaleMate()) return 0;
        if (remaining == 0) return evaluate(board);

        List<Move> legal = board.legalMoves();
        legal.sort(Comparator.comparingInt((Move m) -> captureOrder(board, m)).reversed());
        int best = Integer.MIN_VALUE + 1;
        for (Move move : legal) {
            if (!board.doMove(move)) continue;
            int score = -search(board, remaining - 1, -beta, -alpha, ply + 1);
            board.undoMove();
            best = Math.max(best, score);
            alpha = Math.max(alpha, score);
            if (alpha >= beta) break;
        }
        return best == Integer.MIN_VALUE + 1 ? evaluate(board) : best;
    }

    /** Evaluation is from the side-to-move perspective. */
    private int evaluate(Board board) {
        String placement = board.getFen().split(" ")[0];
        int whiteScore = 0;
        int square = 0;
        for (int i = 0; i < placement.length(); i++) {
            char c = placement.charAt(i);
            if (c == '/') continue;
            if (Character.isDigit(c)) {
                square += c - '0';
                continue;
            }
            int value = switch (Character.toLowerCase(c)) {
                case 'p' -> 100;
                case 'n' -> 320;
                case 'b' -> 330;
                case 'r' -> 500;
                case 'q' -> 900;
                case 'k' -> 0;
                default -> 0;
            };
            // Mild center bonus for minor pieces and pawns.
            int file = square % 8;
            int rank = square / 8;
            int center = 6 - (Math.abs(3 - file) + Math.abs(3 - rank));
            if ("pn".indexOf(Character.toLowerCase(c)) >= 0) value += Math.max(0, center) * 3;
            whiteScore += Character.isUpperCase(c) ? value : -value;
            square++;
        }
        return board.getSideToMove() == Side.WHITE ? whiteScore : -whiteScore;
    }

    private int captureOrder(Board board, Move move) {
        String fen = board.getFen().split(" ")[0];
        String uci = move.toString();
        if (uci.length() < 4) return 0;
        int file = uci.charAt(2) - 'a';
        int rank = 8 - Character.digit(uci.charAt(3), 10);
        int index = rank * 8 + file;
        int sq = 0;
        char target = 0;
        for (int i = 0; i < fen.length() && sq <= index; i++) {
            char c = fen.charAt(i);
            if (c == '/') continue;
            if (Character.isDigit(c)) sq += c - '0';
            else {
                if (sq == index) { target = c; break; }
                sq++;
            }
        }
        if (target == 0) return uci.length() == 5 ? 800 : 0;
        int value = switch (Character.toLowerCase(target)) {
            case 'p' -> 100;
            case 'n', 'b' -> 300;
            case 'r' -> 500;
            case 'q' -> 900;
            case 'k' -> 10_000;
            default -> 0;
        };
        return value + (uci.length() == 5 ? 800 : 0);
    }
}
