import java.io.*;
import java.net.Socket;

public class ClientHandler extends Thread {
    private Socket socket;
    private String nickName;
    private PrintWriter writer;
    private BufferedReader reader;

    public ClientHandler(Socket socket) {
        this.socket = socket;
    }

    public String getNick() {
        return nickName;
    }

    public synchronized void send(String text) {
        if (writer != null) {
            writer.println(text);
        }
    }

    @Override
    public void run() {
        try {
            // 使用 UTF-8 字符集，避免跨平台乱码
            reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), "UTF-8"));
            writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), "UTF-8"), true);
            while (true) {
                String nickLine = reader.readLine();
                if (nickLine == null) return;
                if (!nickLine.startsWith("NICK:")) {
                    continue;
                }
                String nick = nickLine.substring(5).trim();
                if (ChatServer.tryRegister(this, nick)) {
                    nickName = nick;
                    writer.println("OK");
                    break;
                } else {
                    writer.println("NO");
                }
            }
            ChatServer.broadcast("【系统】欢迎 " + nickName + " 加入聊天室！", this);
            ChatServer.log("LOG", "[上线] " + nickName + " " + socket.getRemoteSocketAddress());
            String line = reader.readLine();
            while (line != null) {
                if (line.equals("/quit")) break;
                String out = "[" + nickName + "] " + line;
                ChatServer.broadcast(out, this);
                ChatServer.log("CHAT", out);
            //  再次读入消息，防止死循环。
                line = reader.readLine();
            }
        } catch (IOException e) {
            ChatServer.log("LOG", "[异常断开] " + nickName + " : " + e);
        } finally {
            if (nickName != null) {
            // 先移出在线列表，再广播，保证其他用户看到的消息集合与在线列表一致
                ChatServer.removeHandler(this);
                ChatServer.broadcast("【系统】" + nickName + " 已退出聊天室。", this);
                ChatServer.log("LOG", "[下线] " + nickName);
            }
            try {
                socket.close();
            } catch (IOException e) {
                ChatServer.log("LOG", "[关闭连接失败] " + e);
            }
        }
    }
}
