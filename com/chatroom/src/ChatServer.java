import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.net.ServerSocket;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class ChatServer {
    private static List<ClientHandler> onlineUsers = new ArrayList<>();
    // 分别写入 server.log（运行日志）和 chat.log（聊天消息日志），追加模式，UTF-8。
    private static final PrintWriter runLogWriter = createLogWriter("server.log");
    private static final PrintWriter chatLogWriter = createLogWriter("chat.log");
    public static void main(String[] args) {
        try (ServerSocket serverSocket = new ServerSocket(8888)) {
            System.out.println("聊天室服务器已启动，正在监听8888端口，等待连接...");
            log("LOG", "服务器启动，监听 8888 端口");
            while (true) {
                Socket socket;
                try {
                    socket = serverSocket.accept();
                } catch (IOException e) {
                    log("LOG", "[连接失败] " + e);
                    continue;
                }
                // 每个客户端一个独立子线程处理
                new ClientHandler(socket).start();
            }
        } catch (IOException e) {
            log("LOG", "[服务器异常] " + e);
            System.out.println("服务器异常，详情见 server.log");
        }
    }
//  广播
    public static synchronized void broadcast(String msg, ClientHandler exclude) {
        for (ClientHandler h : onlineUsers) {
            if (h != exclude) {
                h.send(msg);
            }
        }
    }

    public static synchronized void removeHandler(ClientHandler h) {
        onlineUsers.remove(h);
    }
    // 在一次锁内完成"判空 + 查重 + 加入"，保证昵称唯一性。
    public static synchronized boolean tryRegister(ClientHandler h, String nick) {
    //  判空
        if (nick == null || nick.isEmpty()) {
            return false;
        }
    //  查重
        for (ClientHandler u : onlineUsers) {
            if (nick.equals(u.getNick())) {
                return false;
            }
        }
    //  加入
        onlineUsers.add(h);
        return true;
    }
//  写日志：type 为 LOG（运行日志→server.log）或 CHAT（聊天消息日志→chat.log），带时间戳
    public static synchronized void log(String type, String msg) {
        String time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
        PrintWriter target;
        if("CHAT".equals(type)) {
            target = chatLogWriter;
        } else {
            target = runLogWriter;
        }
        target.println("[" + time + "] [" + type + "] " + msg);
        target.flush();
    }

    private static PrintWriter createLogWriter(String fileName) {
        try {
            return new PrintWriter(new OutputStreamWriter(new FileOutputStream(fileName, true), "UTF-8"), true);
        } catch (IOException e) {
            // 日志文件打不开时降级输出到控制台，保证服务仍可运行
            return new PrintWriter(System.out, true);
        }
    }
}
