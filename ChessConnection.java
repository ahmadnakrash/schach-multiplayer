package de.ahmadnakrash.chess;

import java.io.Closeable;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ProtocolException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** One peer-to-peer match. Network I/O runs off the JavaFX application thread. */
final class ChessConnection implements AutoCloseable {
    static final int DEFAULT_PORT = 5050;
    private static final int PROTOCOL = 0x43485301;
    private static final int TIMEOUT_MS = 8_000;
    private static final Pattern MOVE = Pattern.compile("[a-h][1-8][a-h][1-8][qrbn]?");

    interface Listener {
        void waiting(ChessConnection connection, String addresses, int port);
        void connected(ChessConnection connection);
        void received(ChessConnection connection, String move) throws InterruptedException;
        void disconnected(ChessConnection connection, String message);
    }

    private final String address;
    private final int port;
    private final Listener listener;
    private final ServerSocket server;
    private Socket socket;
    private Thread reader;
    private boolean closed;
    private volatile DataOutputStream output;

    ChessConnection(boolean host, String address, int port, Listener listener) throws IOException {
        this.address = address;
        this.port = port;
        this.listener = listener;
        server = host ? new ServerSocket() : null;
        socket = host ? null : new Socket();
    }

    boolean isHost() {
        return server != null;
    }

    synchronized void start() {
        reader = Thread.ofVirtual().unstarted(this::run);
        reader.start();
    }

    void send(String move) {
        DataOutputStream writer = output;
        Thread.startVirtualThread(() -> {
            try {
                synchronized (writer) {
                    writer.writeUTF(move);
                    writer.flush();
                }
            } catch (IOException e) {
                end("Could not send your move. The connection was lost.");
            }
        });
    }

    private void run() {
        try {
            Socket peer = socket;
            if (isHost()) {
                server.setReuseAddress(true);
                server.bind(new InetSocketAddress(port));
                listener.waiting(this, hostAddresses(), server.getLocalPort());
                peer = server.accept();
                if (!register(peer)) {
                    peer.close();
                    return;
                }
                server.close();
            } else {
                peer.connect(new InetSocketAddress(address, port), TIMEOUT_MS);
            }

            peer.setTcpNoDelay(true);
            peer.setKeepAlive(true);
            peer.setSoTimeout(TIMEOUT_MS);
            DataInputStream input = new DataInputStream(peer.getInputStream());
            DataOutputStream writer = new DataOutputStream(peer.getOutputStream());
            handshake(input, writer);
            peer.setSoTimeout(0);
            readMatch(input, writer);
        } catch (EOFException e) {
            end("Your friend disconnected.");
        } catch (SocketTimeoutException e) {
            end("Connection timed out. Check the host address and port, then try again.");
        } catch (ProtocolException e) {
            end(e.getMessage());
        } catch (IOException e) {
            end("Connection ended: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            close();
        }
    }

    private static void handshake(DataInputStream input, DataOutputStream writer) throws IOException {
        writer.writeInt(PROTOCOL);
        writer.flush();
        if (input.readInt() != PROTOCOL) {
            throw new ProtocolException("Your friend needs the same version of Java Chess AI.");
        }
    }

    private void readMatch(DataInputStream input, DataOutputStream writer)
            throws IOException, InterruptedException {
        output = writer;
        listener.connected(this);
        while (true) {
            String move = input.readUTF();
            if (!MOVE.matcher(move).matches()) throw new ProtocolException("Your friend sent an invalid move.");
            listener.received(this, move);
        }
    }

    private synchronized boolean register(Socket peer) {
        if (closed) return false;
        socket = peer;
        return true;
    }

    private static String hostAddresses() throws SocketException {
        return NetworkInterface.networkInterfaces()
                .flatMap(NetworkInterface::inetAddresses)
                .filter(address -> address instanceof Inet4Address)
                .filter(address -> !address.isLoopbackAddress() && !address.isLinkLocalAddress())
                .map(InetAddress::getHostAddress)
                .distinct()
                .sorted()
                .collect(Collectors.joining(", "));
    }

    private void end(String message) {
        if (closeConnection()) listener.disconnected(this, message);
    }

    @Override
    public void close() {
        closeConnection();
    }

    private synchronized boolean closeConnection() {
        if (closed) return false;
        closed = true;
        closeQuietly(server);
        closeQuietly(socket);
        if (reader != null && reader != Thread.currentThread()) reader.interrupt();
        return true;
    }

    private static void closeQuietly(Closeable resource) {
        if (resource == null) return;
        try {
            resource.close();
        } catch (IOException ignored) {
            // The connection is already ending.
        }
    }
}
