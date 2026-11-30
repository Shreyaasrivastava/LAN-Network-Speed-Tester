import java.io.*;
import java.net.*;

// Server side of the LAN speed tester.
// It waits for a client and either receives data (upload test)
// or sends data (download test).
public class Server {

    static final int PORT = 5000;

    public static void main(String[] args) throws IOException {
        ServerSocket ss = new ServerSocket(PORT);
        System.out.println("Server started on port " + PORT);

        while (true) {
            Socket s = ss.accept();
            System.out.println("Client connected: " + s.getInetAddress().getHostAddress());
            // each client gets its own thread
            ClientHandler handler = new ClientHandler(s);
            handler.start();
        }
    }
}

// Thread that talks to one client
class ClientHandler extends Thread {

    Socket socket;

    ClientHandler(Socket socket) {
        this.socket = socket;
    }

    public void run() {
        DataInputStream in = null;
        DataOutputStream out = null;
        try {
            in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
            out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));

            String command = in.readUTF();
            int mb = in.readInt();
            long totalBytes = (long) mb * 1024 * 1024;
            byte[] buffer = new byte[8192];

            if (command.equals("UPLOAD")) {
                long received = 0;
                while (received < totalBytes) {
                    int toRead = (int) Math.min(buffer.length, totalBytes - received);
                    int n = in.read(buffer, 0, toRead);
                    if (n == -1) break;
                    received += n;
                }
                // tell the client we got everything
                out.writeUTF("DONE");
                out.writeLong(received);
                out.flush();
                System.out.println("Upload test: got " + mb + " MB");

            } else if (command.equals("DOWNLOAD")) {
                long sent = 0;
                while (sent < totalBytes) {
                    int toSend = (int) Math.min(buffer.length, totalBytes - sent);
                    out.write(buffer, 0, toSend);
                    sent += toSend;
                }
                out.flush();
                System.out.println("Download test: sent " + mb + " MB");

            } else {
                System.out.println("Unknown command: " + command);
            }

        } catch (IOException e) {
            System.out.println("Connection problem: " + e.getMessage());
        } finally {
            try {
                socket.close();
            } catch (IOException e) {
                // nothing to do
            }
        }
    }
}