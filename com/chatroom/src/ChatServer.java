import java.io.IOException;
import java.net.Socket;
import java.net.ServerSocket;
import java.util.ArrayList;
import java.util.List;

public class ChatServer {
    private static List<ClientHandler> onlineUsers = new ArrayList<>();

    public static void main(String[] args) {
        ServerSocket serverSocket = null;
        try {
            serverSocket = new ServerSocket(8888);
            System.out.println("聊天室服务器已启动，正在监听8888端口，等待连接...");
            while (true) {
                Socket socket = serverSocket.accept();
                new ClientHandler(socket).start();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static synchronized void broadcast(String msg, ClientHandler exclude) {
        for (ClientHandler h : onlineUsers) {
            if (h != exclude) {
                h.send(msg);
            }
        }
    }

    public static synchronized void addHandler(ClientHandler h) {
        onlineUsers.add(h);
    }

    public static synchronized void removeHandler(ClientHandler h) {
        onlineUsers.remove(h);
    }

    public static synchronized boolean nickExist(String nick) {
        for (ClientHandler h : onlineUsers) {
            if (h.getNick() != null && h.getNick().equals(nick)) {
                return true;
            }
        }
        return false;
    }
}
